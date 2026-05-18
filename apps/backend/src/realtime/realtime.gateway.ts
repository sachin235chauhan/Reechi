import { Logger } from '@nestjs/common';
import {
  OnGatewayConnection,
  OnGatewayDisconnect,
  OnGatewayInit,
  WebSocketGateway,
  WebSocketServer,
} from '@nestjs/websockets';
import { randomUUID } from 'node:crypto';
import type { IncomingMessage } from 'node:http';
import { WebSocket, WebSocketServer as WsServer } from 'ws';

import { AuthService } from '../auth/auth.service';
import { ReechiJwtPayload } from '../auth/auth.types';
import { ROOM_EVENT, RoomEventEnvelope } from '../room/room.events';
import { RoomService } from '../room/room.service';
import { ChatRateLimiter } from './chat-rate-limiter.service';
import { RoomFanoutService } from './room-fanout.service';

/**
 * Plain WebSocket gateway. Wire format (JSON):
 *
 *   { v: 1, t: <type>, p: <payload>, id?: <correlation>, ts?: <epoch ms> }
 *
 * Client → server types:  auth.hello, room.join, room.leave, room.heartbeat, chat.send
 * Server → client types:  auth.ok, auth.error, room.snapshot, room.member.{joined,left},
 *                          chat.broadcast, system.error, system.kicked
 *
 * Flow:
 *   1. WS connects; client sends `auth.hello` within AUTH_GRACE_MS or we close.
 *   2. After auth, client sends `room.join`; we subscribe to that room's
 *      Redis channel and send a `room.snapshot`.
 *   3. Chat / gift events are validated, persisted by their domain services
 *      (gifts in 5C), then published to Redis. Fanout broadcasts to all pods.
 */
@WebSocketGateway({ path: '/ws', cors: { origin: '*' } })
export class RealtimeGateway implements OnGatewayInit, OnGatewayConnection, OnGatewayDisconnect {
  private readonly logger = new Logger(RealtimeGateway.name);
  private static readonly AUTH_GRACE_MS = 5_000;
  private static readonly HEARTBEAT_MS = 30_000;
  private static readonly MAX_CHAT_LEN = 500;
  private static readonly PROTO_VERSION = 1;

  @WebSocketServer() server!: WsServer;

  /** Per-connection state. Map keyed by socket. */
  private readonly clients = new Map<WebSocket, ClientState>();

  constructor(
    private readonly auth: AuthService,
    private readonly rooms: RoomService,
    private readonly fanout: RoomFanoutService,
    private readonly chatLimiter: ChatRateLimiter,
  ) {}

  // ─── Lifecycle ───────────────────────────────────────────

  afterInit(): void {
    setInterval(() => this.heartbeatSweep(), RealtimeGateway.HEARTBEAT_MS).unref();
  }

  handleConnection(socket: WebSocket, _req: IncomingMessage): void {
    const state: ClientState = {
      id: randomUUID(),
      authed: false,
      lastSeen: Date.now(),
      authTimer: setTimeout(() => {
        if (!state.authed) {
          this.send(socket, 'auth.error', { code: 'UNAUTHORIZED', message: 'auth.hello timed out' });
          socket.close(4401, 'auth_timeout');
        }
      }, RealtimeGateway.AUTH_GRACE_MS),
    };
    this.clients.set(socket, state);

    socket.on('message', (raw) => this.onMessage(socket, raw.toString()));
    socket.on('pong', () => this.touch(socket));
    socket.on('close', () => this.handleDisconnect(socket));
  }

  handleDisconnect(socket: WebSocket): void {
    const state = this.clients.get(socket);
    if (!state) return;
    if (state.authTimer) clearTimeout(state.authTimer);
    state.unsubscribe?.();
    if (state.userId && state.roomId) {
      // Best-effort presence cleanup; safe to fire-and-forget.
      this.rooms.forceLeave(state.userId, state.roomId).catch((err) => {
        this.logger.warn(`forceLeave failed: ${(err as Error).message}`);
      });
    }
    this.clients.delete(socket);
  }

  // ─── Inbound dispatch ────────────────────────────────────

  private async onMessage(socket: WebSocket, raw: string): Promise<void> {
    if (raw.length > 8 * 1024) {
      // Hard cap. Anything bigger is suspicious.
      return this.fail(socket, 'INVALID_PAYLOAD', 'message too large');
    }
    const state = this.clients.get(socket);
    if (!state) return;

    let envelope: WireEnvelope<unknown>;
    try {
      envelope = JSON.parse(raw);
    } catch {
      return this.fail(socket, 'INVALID_PAYLOAD', 'malformed json');
    }
    if (envelope?.v !== RealtimeGateway.PROTO_VERSION || typeof envelope.t !== 'string') {
      return this.fail(socket, 'INVALID_PAYLOAD', 'bad envelope');
    }
    this.touch(socket);

    try {
      switch (envelope.t) {
        case 'auth.hello':
          return this.handleHello(socket, envelope.p as { jwt: string });
        case 'room.heartbeat':
          return; // touch() already updated lastSeen
        case 'room.join':
          return this.handleJoin(socket, envelope.p as { roomId: string; passcode?: string });
        case 'room.leave':
          return this.handleLeave(socket);
        case 'chat.send':
          return this.handleChat(socket, envelope.p as ChatSend);
        default:
          return this.fail(socket, 'INVALID_PAYLOAD', `unknown type ${envelope.t}`);
      }
    } catch (err) {
      this.logger.error(`onMessage error: ${(err as Error).message}`);
      this.fail(socket, 'INTERNAL', 'unexpected error');
    }
  }

  // ─── Handlers ────────────────────────────────────────────

  private async handleHello(socket: WebSocket, p: { jwt?: string }): Promise<void> {
    const state = this.clients.get(socket);
    if (!state || state.authed) return;
    if (!p?.jwt) return this.fail(socket, 'UNAUTHORIZED', 'missing jwt');

    let decoded: ReechiJwtPayload;
    try {
      decoded = await this.auth.verifyJwt(p.jwt);
    } catch {
      this.send(socket, 'auth.error', { code: 'UNAUTHORIZED', message: 'invalid jwt' });
      socket.close(4401, 'invalid_jwt');
      return;
    }
    if (state.authTimer) clearTimeout(state.authTimer);
    state.authed = true;
    state.userId = decoded.sub;
    state.username = decoded.username;
    this.send(socket, 'auth.ok', { userId: decoded.sub });
  }

  private async handleJoin(
    socket: WebSocket,
    p: { roomId?: string; passcode?: string },
  ): Promise<void> {
    const state = this.requireAuth(socket);
    if (!state) return;
    if (!p?.roomId) return this.fail(socket, 'INVALID_PAYLOAD', 'missing roomId');

    // Defensive: if already in a room, drop the previous subscription first.
    state.unsubscribe?.();
    if (state.roomId && state.roomId !== p.roomId) {
      await this.rooms.forceLeave(state.userId!, state.roomId);
    }

    const { agora } = await this.rooms.join(state.userId!, p.roomId, p.passcode);
    const members = await this.rooms.snapshot(p.roomId);

    state.roomId = p.roomId;
    state.unsubscribe = this.fanout.on(p.roomId, (e) => this.onRoomEvent(socket, e));

    this.send(socket, 'room.snapshot', {
      roomId: p.roomId,
      members,
      agoraToken: agora.token,
      agoraChannel: agora.channel,
      agoraUid: agora.uid,
      expiresAt: agora.expiresAt,
    });
  }

  private async handleLeave(socket: WebSocket): Promise<void> {
    const state = this.clients.get(socket);
    if (!state?.userId || !state.roomId) return;
    state.unsubscribe?.();
    state.unsubscribe = undefined;
    await this.rooms.leave(state.userId, state.roomId).catch(() => undefined);
    state.roomId = undefined;
  }

  private async handleChat(socket: WebSocket, p: ChatSend): Promise<void> {
    const state = this.requireAuth(socket);
    if (!state) return;
    if (!state.roomId) return this.fail(socket, 'INVALID_PAYLOAD', 'not in a room');
    if (!p?.text || typeof p.text !== 'string') {
      return this.fail(socket, 'INVALID_PAYLOAD', 'missing text');
    }
    const text = p.text.trim();
    if (text.length === 0 || text.length > RealtimeGateway.MAX_CHAT_LEN) {
      return this.fail(socket, 'INVALID_PAYLOAD', 'text length out of range');
    }

    const limit = await this.chatLimiter.check(state.userId!, state.roomId);
    if (!limit.allowed) return this.fail(socket, 'RATE_LIMITED', limit.reason ?? 'slow down');

    // Publish via Redis so all pods serving this room broadcast it.
    // Hot chat lives in Redis stream; archive job (Phase 5C) drains to Postgres.
    const payload = {
      roomId: state.roomId,
      msgId: randomUUID(),
      userId: state.userId!,
      text,
      ts: Date.now(),
    };
    await this.rooms.publishExternal(state.roomId, ROOM_EVENT.CHAT, payload);
  }

  // ─── Outbound (pub/sub → socket) ─────────────────────────

  private onRoomEvent(socket: WebSocket, e: RoomEventEnvelope): void {
    // Strip server-internal fields; map Redis event → public WS message.
    switch (e.e) {
      case ROOM_EVENT.MEMBER_JOINED:
        return this.send(socket, 'room.member.joined', e.payload, e.ts);
      case ROOM_EVENT.MEMBER_LEFT:
        return this.send(socket, 'room.member.left', e.payload, e.ts);
      case ROOM_EVENT.CHAT:
        return this.send(socket, 'chat.broadcast', e.payload, e.ts);
      case ROOM_EVENT.GIFT:
        return this.send(socket, 'gift.broadcast', e.payload, e.ts);
      case ROOM_EVENT.KICKED: {
        const state = this.clients.get(socket);
        const target = (e.payload as { userId?: string })?.userId;
        if (state?.userId && target === state.userId) {
          this.send(socket, 'system.kicked', e.payload, e.ts);
          socket.close(4403, 'kicked');
        }
        return;
      }
    }
  }

  // ─── Helpers ─────────────────────────────────────────────

  private requireAuth(socket: WebSocket): ClientState | null {
    const state = this.clients.get(socket);
    if (!state?.authed) {
      this.fail(socket, 'UNAUTHORIZED', 'auth required');
      return null;
    }
    return state;
  }

  private send<T>(socket: WebSocket, t: string, p: T, ts?: number): void {
    if (socket.readyState !== WebSocket.OPEN) return;
    const envelope: WireEnvelope<T> = { v: RealtimeGateway.PROTO_VERSION, t, p, ts: ts ?? Date.now() };
    socket.send(JSON.stringify(envelope));
  }

  private fail(socket: WebSocket, code: string, message: string): void {
    this.send(socket, 'system.error', { code, message });
  }

  private touch(socket: WebSocket): void {
    const s = this.clients.get(socket);
    if (s) s.lastSeen = Date.now();
  }

  private heartbeatSweep(): void {
    const cutoff = Date.now() - 3 * RealtimeGateway.HEARTBEAT_MS;
    for (const [socket, state] of this.clients) {
      if (state.lastSeen < cutoff) {
        try { socket.terminate(); } catch { /* noop */ }
        continue;
      }
      try { socket.ping(); } catch { /* noop */ }
    }
  }
}

// ─── Local types ───────────────────────────────────────────

interface ClientState {
  id: string;
  authed: boolean;
  userId?: string;
  username?: string;
  roomId?: string;
  lastSeen: number;
  authTimer?: NodeJS.Timeout;
  unsubscribe?: () => void;
}

interface WireEnvelope<T> {
  v: number;
  t: string;
  p: T;
  id?: string;
  ts?: number;
}

interface ChatSend {
  text: string;
  clientMsgId?: string;
}
