import { Inject, Injectable, Logger, OnModuleDestroy, OnModuleInit } from '@nestjs/common';
import Redis from 'ioredis';

import { REDIS_SUBSCRIBER } from '../infra/redis/redis.module';
import {
  ROOM_CHANNEL_PREFIX,
  RoomEventEnvelope,
  RoomEventName,
  roomChannel,
} from '../room/room.events';

type Listener = (e: RoomEventEnvelope) => void;

/**
 * Bridges Redis pub/sub to in-process subscribers. The gateway wires one
 * listener per room channel that broadcasts to all sockets connected to
 * *this* pod for that room.
 *
 * We use Redis pattern subscription (PSUBSCRIBE) on `room:*` so we don't
 * need to subscribe/unsubscribe per room — drastically simpler than the
 * naive approach. The trade-off: every pod sees every room event. At our
 * MVP scale (few hundred concurrent rooms) the bandwidth is trivial; if it
 * becomes a problem, we partition by hashing roomId → channel shard.
 */
@Injectable()
export class RoomFanoutService implements OnModuleInit, OnModuleDestroy {
  private readonly logger = new Logger(RoomFanoutService.name);
  private readonly listeners = new Map<string, Set<Listener>>();

  constructor(@Inject(REDIS_SUBSCRIBER) private readonly sub: Redis) {}

  async onModuleInit() {
    await this.sub.psubscribe(`${ROOM_CHANNEL_PREFIX}*`);
    this.sub.on('pmessage', (_pattern, channel, message) => this.dispatch(channel, message));
  }

  async onModuleDestroy() {
    await this.sub.punsubscribe(`${ROOM_CHANNEL_PREFIX}*`).catch(() => undefined);
  }

  on(roomId: string, listener: Listener): () => void {
    const key = roomChannel(roomId);
    let set = this.listeners.get(key);
    if (!set) {
      set = new Set();
      this.listeners.set(key, set);
    }
    set.add(listener);
    return () => {
      const s = this.listeners.get(key);
      s?.delete(listener);
      if (s && s.size === 0) this.listeners.delete(key);
    };
  }

  private dispatch(channel: string, message: string): void {
    const set = this.listeners.get(channel);
    if (!set || set.size === 0) return;
    let envelope: RoomEventEnvelope;
    try {
      envelope = JSON.parse(message);
    } catch (err) {
      this.logger.warn(`Bad room event on ${channel}: ${(err as Error).message}`);
      return;
    }
    for (const listener of set) {
      try {
        listener(envelope);
      } catch (err) {
        this.logger.error(`Listener error: ${(err as Error).message}`);
      }
    }
  }

  // Useful from tests / health checks.
  knownEvents(): RoomEventName[] {
    return ['room.member.joined', 'room.member.left', 'chat.broadcast', 'gift.broadcast', 'system.kicked'];
  }
}
