/**
 * WebSocket protocol shared by client and server. Versioned via `v` so we can
 * evolve the wire format without breaking older clients.
 *
 * Wire envelope: { v: 1, t: <type>, p: <payload>, id?: <client-correlation-id> }
 */

export const WS_PROTOCOL_VERSION = 1 as const;

/** Client → Server message types. */
export type ClientMessageType =
  | 'auth.hello'
  | 'room.join'
  | 'room.leave'
  | 'room.heartbeat'
  | 'chat.send'
  | 'gift.send'
  | 'game.intent'           // generic game action (dice roll, card play, ...)
  | 'mod.mute'
  | 'mod.kick';

/** Server → Client message types. */
export type ServerMessageType =
  | 'auth.ok'
  | 'auth.error'
  | 'room.snapshot'         // full room state on join
  | 'room.member.joined'
  | 'room.member.left'
  | 'chat.broadcast'
  | 'gift.broadcast'        // triggers animation for everyone
  | 'game.event'            // authoritative game state update
  | 'system.error'
  | 'system.kicked';

export interface WsEnvelope<T extends string, P> {
  v: typeof WS_PROTOCOL_VERSION;
  t: T;
  p: P;
  /** Optional client-generated correlation id for request/response patterns. */
  id?: string;
  /** Server-stamped epoch millis. Helps clients detect clock skew. */
  ts?: number;
}

/* ─── Client payloads ─────────────────────────────────────── */

export interface HelloPayload {
  jwt: string;
  appVersion: string;
  platform: 'android' | 'ios' | 'web';
  locale: string;
}

export interface RoomJoinPayload {
  roomId: string;
  passcode?: string;
}

export interface ChatSendPayload {
  roomId: string;
  text: string;             // <= 500 chars; server enforces
  clientMsgId: string;      // for idempotency / dedupe
}

export interface GiftSendPayload {
  roomId: string;
  receiverId: string;
  giftId: string;
  qty: number;              // 1..99
  clientTxnId: string;      // idempotency key
}

export interface GameIntentPayload {
  sessionId: string;
  type: string;             // game-specific: ROLL_DICE, PLAY_CARD, ...
  data: Record<string, unknown>;
  seq: number;              // monotonic per client
}

/* ─── Server payloads ─────────────────────────────────────── */

export interface RoomSnapshotPayload {
  roomId: string;
  hostId: string;
  members: Array<{
    userId: string;
    displayName: string;
    avatarUrl?: string;
    role: 'HOST' | 'CO_HOST' | 'SPEAKER' | 'AUDIENCE';
    seatIndex: number | null;
    isMuted: boolean;
  }>;
  agoraToken?: string;
  agoraChannel: string;
  expiresAt: number;        // epoch millis (token lifetime)
}

export interface ChatBroadcastPayload {
  roomId: string;
  msgId: string;
  userId: string;
  text: string;
  ts: number;
}

export interface GiftBroadcastPayload {
  roomId: string;
  txnId: string;
  senderId: string;
  receiverId: string;
  giftId: string;
  qty: number;
  comboCount: number;       // server-computed combo
}

export interface GameEventPayload {
  sessionId: string;
  seq: number;
  type: string;
  state: Record<string, unknown>;   // authoritative snapshot
}

export interface SystemErrorPayload {
  code:
    | 'UNAUTHORIZED'
    | 'RATE_LIMITED'
    | 'ROOM_FULL'
    | 'ROOM_LOCKED'
    | 'INSUFFICIENT_COINS'
    | 'INVALID_PAYLOAD'
    | 'INTERNAL';
  message: string;
}
