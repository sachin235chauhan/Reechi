import { Module } from '@nestjs/common';
import { ConfigModule } from '@nestjs/config';
import { TerminusModule } from '@nestjs/terminus';
import { ThrottlerModule } from '@nestjs/throttler';

import { AuthModule } from './auth/auth.module';
import { HealthController } from './health/health.controller';
import { PrismaModule } from './infra/prisma/prisma.module';
import { RedisModule } from './infra/redis/redis.module';
import { RealtimeModule } from './realtime/realtime.module';
import { RoomModule } from './room/room.module';

@Module({
  imports: [
    ConfigModule.forRoot({
      isGlobal: true,
      envFilePath: ['.env.local', '.env'],
    }),
    ThrottlerModule.forRoot([
      // Global anti-spam baseline. Per-route overrides via @Throttle.
      { name: 'short', ttl: 1_000, limit: 10 },
      { name: 'long', ttl: 60_000, limit: 200 },
    ]),
    TerminusModule,
    PrismaModule,
    RedisModule,
    AuthModule,
    RoomModule,
    RealtimeModule,
    // Phase 5B will add: UserModule, OnboardingModule.
    // Phase 5C will add: WalletModule, GiftModule, PaymentModule.
  ],
  controllers: [HealthController],
})
export class AppModule {}
