import { Module } from '@nestjs/common';
import { ConfigModule } from '@nestjs/config';
import { TerminusModule } from '@nestjs/terminus';
import { ThrottlerModule } from '@nestjs/throttler';

import { HealthController } from './health/health.controller';

@Module({
  imports: [
    ConfigModule.forRoot({
      isGlobal: true,
      envFilePath: ['.env.local', '.env'],
    }),
    ThrottlerModule.forRoot([
      // Global anti-spam baseline. Per-route overrides via @Throttle.
      { name: 'short', ttl: 1_000, limit: 10 },
      { name: 'long',  ttl: 60_000, limit: 200 },
    ]),
    TerminusModule,
    // Phase 5 will add: PrismaModule, AuthModule, UserModule, RoomModule,
    // GiftModule, GameModule, RealtimeModule, PaymentModule, AdminModule.
  ],
  controllers: [HealthController],
})
export class AppModule {}
