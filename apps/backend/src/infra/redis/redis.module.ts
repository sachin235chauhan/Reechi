import { Global, Module } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import Redis from 'ioredis';

export const REDIS_PRIMARY = 'REDIS_PRIMARY';
export const REDIS_SUBSCRIBER = 'REDIS_SUBSCRIBER';

/**
 * Two clients: one for commands and PUBLISH, one dedicated for SUBSCRIBE
 * (ioredis can't reuse a connection that's in subscriber mode for other
 * commands).
 */
@Global()
@Module({
  providers: [
    {
      provide: REDIS_PRIMARY,
      inject: [ConfigService],
      useFactory: (config: ConfigService) =>
        new Redis(config.get<string>('REDIS_URL') ?? 'redis://localhost:6379', {
          maxRetriesPerRequest: 3,
          enableReadyCheck: true,
          lazyConnect: false,
        }),
    },
    {
      provide: REDIS_SUBSCRIBER,
      inject: [ConfigService],
      useFactory: (config: ConfigService) =>
        new Redis(config.get<string>('REDIS_URL') ?? 'redis://localhost:6379', {
          maxRetriesPerRequest: null, // subscribers should never give up
          enableReadyCheck: true,
        }),
    },
  ],
  exports: [REDIS_PRIMARY, REDIS_SUBSCRIBER],
})
export class RedisModule {}
