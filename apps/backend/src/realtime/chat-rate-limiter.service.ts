import { Inject, Injectable } from '@nestjs/common';
import Redis from 'ioredis';

import { REDIS_PRIMARY } from '../infra/redis/redis.module';

/**
 * Sliding-window rate limit for in-room chat. We keep two counters per user:
 *   short — 1 message / second
 *   long  — 30 messages / minute
 *
 * Both implemented as INCR + EXPIRE-on-first-write. Cheap, and doesn't need
 * Redis Lua. False-positive risk on the boundary tick is acceptable; chat
 * spam doesn't need millisecond precision.
 */
@Injectable()
export class ChatRateLimiter {
  constructor(@Inject(REDIS_PRIMARY) private readonly redis: Redis) {}

  async check(userId: string, roomId: string): Promise<{ allowed: boolean; reason?: string }> {
    const shortKey = `rl:chat:s:${userId}:${roomId}`;
    const longKey = `rl:chat:l:${userId}:${roomId}`;

    const [s, l] = await Promise.all([this.bump(shortKey, 1), this.bump(longKey, 60)]);

    if (s > 1) return { allowed: false, reason: 'Slow down — 1 msg/sec' };
    if (l > 30) return { allowed: false, reason: 'Chat cooldown — try again in a minute' };
    return { allowed: true };
  }

  private async bump(key: string, ttlSeconds: number): Promise<number> {
    const v = await this.redis.incr(key);
    if (v === 1) await this.redis.expire(key, ttlSeconds);
    return v;
  }
}
