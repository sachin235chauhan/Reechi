import {
  BadRequestException,
  ConflictException,
  ForbiddenException,
  Inject,
  Injectable,
  NotFoundException,
} from '@nestjs/common';
import { Prisma, Room, RoomRole, RoomType } from '@prisma/client';
import * as bcrypt from 'bcryptjs';
import Redis from 'ioredis';
import { randomUUID } from 'node:crypto';

import { PrismaService } from '../infra/prisma/prisma.service';
import { REDIS_PRIMARY } from '../infra/redis/redis.module';
import { AgoraToken, AgoraTokenService } from '../voice/agora-token.service';
import { CreateRoomDto } from './dto/create-room.dto';
import { ROOM_EVENT, roomChannel } from './room.events';

/**
 * Room state lives in Postgres (source of truth) and Redis (hot cache).
 *
 *   redis: room:<id>:members  → SET of userIds (presence)
 *   redis: room:<id>           → pub/sub channel for fan-out
 *
 * The gateway is the only WS layer; this service knows nothing about sockets.
 */
@Injectable()
export class RoomService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly agora: AgoraTokenService,
    @Inject(REDIS_PRIMARY) private readonly redis: Redis,
  ) {}

  // ─── Discovery ───────────────────────────────────────────

  async discover(
    userId: string,
    opts: { language?: string; category?: string; cursor?: string; limit: number },
  ) {
    // Fall back to caller's stored language if none provided (regional UX).
    let language = opts.language;
    if (!language) {
      const me = await this.prisma.user.findUnique({
        where: { id: userId },
        select: { language: true },
      });
      language = me?.language;
    }

    const where: Prisma.RoomWhereInput = {
      isLive: true,
      ...(language ? { language } : {}),
      ...(opts.category ? { category: opts.category } : {}),
    };

    const items = await this.prisma.room.findMany({
      where,
      orderBy: [{ startedAt: 'desc' }],
      take: opts.limit + 1,
      ...(opts.cursor ? { skip: 1, cursor: { id: opts.cursor } } : {}),
      select: {
        id: true, hostId: true, title: true, description: true, coverUrl: true,
        type: true, category: true, language: true, maxSeats: true, isLive: true,
      },
    });

    const hasMore = items.length > opts.limit;
    const page = hasMore ? items.slice(0, opts.limit) : items;
    const nextCursor = hasMore ? page[page.length - 1].id : null;

    // Live member counts come from Redis (cheap SCARD).
    const counts = await Promise.all(
      page.map((r) => this.redis.scard(`room:${r.id}:members`)),
    );

    return {
      items: page.map((r, i) => ({ ...r, memberCount: counts[i] })),
      nextCursor,
    };
  }

  // ─── Create / Join / Leave ───────────────────────────────

  async create(hostId: string, dto: CreateRoomDto): Promise<{ room: Room; agora: AgoraToken }> {
    const passcodeHash = dto.passcode ? await bcrypt.hash(dto.passcode, 10) : null;
    const agoraChannel = `r-${randomUUID()}`;

    const room = await this.prisma.room.create({
      data: {
        hostId,
        title: dto.title,
        description: dto.description,
        category: dto.category,
        language: dto.language,
        type: dto.type ?? RoomType.PUBLIC,
        maxSeats: dto.maxSeats,
        passcodeHash,
        agoraChannel,
        isLive: true,
        startedAt: new Date(),
        members: {
          create: { userId: hostId, role: RoomRole.HOST, seatIndex: 0 },
        },
      },
    });

    await this.redis.sadd(`room:${room.id}:members`, hostId);
    const agora = this.agora.generate(agoraChannel, hostId, 'PUBLISHER');
    return { room, agora };
  }

  async join(userId: string, roomId: string, passcode?: string) {
    const room = await this.prisma.room.findUnique({ where: { id: roomId } });
    if (!room || !room.isLive) throw new NotFoundException('Room not found');

    if (room.passcodeHash) {
      if (!passcode) throw new ForbiddenException('Passcode required');
      const ok = await bcrypt.compare(passcode, room.passcodeHash);
      if (!ok) throw new ForbiddenException('Wrong passcode');
    }

    // Capacity check uses Redis presence, not Postgres history rows.
    const live = await this.redis.scard(`room:${roomId}:members`);
    if (live >= room.maxSeats * 4) {
      // 4x audience cap; tweak via FeatureFlag later.
      throw new ConflictException('Room is full');
    }

    // Upsert membership row; use SPEAKER for the host, AUDIENCE otherwise.
    const role = room.hostId === userId ? RoomRole.HOST : RoomRole.AUDIENCE;
    await this.prisma.roomMember.upsert({
      where: { roomId_userId: { roomId, userId } },
      update: { leftAt: null, role },
      create: { roomId, userId, role },
    });
    await this.redis.sadd(`room:${roomId}:members`, userId);

    const agora = this.agora.generate(room.agoraChannel, userId, 'PUBLISHER');

    // Publish join event for the room channel; the WS gateway translates.
    await this.publish(roomId, ROOM_EVENT.MEMBER_JOINED, { userId, role });

    return { room, agora };
  }

  async leave(userId: string, roomId: string): Promise<{ ok: true }> {
    const updated = await this.prisma.roomMember.updateMany({
      where: { roomId, userId, leftAt: null },
      data: { leftAt: new Date() },
    });
    if (updated.count === 0) {
      throw new BadRequestException('Not a member of this room');
    }
    await this.redis.srem(`room:${roomId}:members`, userId);
    await this.publish(roomId, ROOM_EVENT.MEMBER_LEFT, { userId });
    return { ok: true };
  }

  // ─── Presence helpers (used by gateway on disconnect) ────

  async forceLeave(userId: string, roomId: string): Promise<void> {
    await this.prisma.roomMember
      .updateMany({
        where: { roomId, userId, leftAt: null },
        data: { leftAt: new Date() },
      })
      .catch(() => undefined);
    await this.redis.srem(`room:${roomId}:members`, userId);
    await this.publish(roomId, ROOM_EVENT.MEMBER_LEFT, { userId });
  }

  async snapshot(roomId: string) {
    const members = await this.prisma.roomMember.findMany({
      where: { roomId, leftAt: null },
      include: {
        user: { select: { id: true, displayName: true, avatarUrl: true } },
      },
      orderBy: [{ role: 'asc' }, { joinedAt: 'asc' }],
    });
    return members.map((m) => ({
      userId: m.user.id,
      displayName: m.user.displayName,
      avatarUrl: m.user.avatarUrl,
      role: m.role,
      seatIndex: m.seatIndex,
      isMuted: m.isMuted,
    }));
  }

  // ─── Internal pub/sub ────────────────────────────────────

  /**
   * Public façade for other services (chat gateway, gift service) to publish
   * into the same room channel. Keeps the channel-naming scheme owned by
   * one module.
   */
  async publishExternal(roomId: string, e: string, payload: unknown): Promise<void> {
    await this.publish(roomId, e, payload);
  }

  private async publish(roomId: string, e: string, payload: unknown) {
    await this.redis.publish(
      roomChannel(roomId),
      JSON.stringify({ e, roomId, payload, ts: Date.now() }),
    );
  }
}
