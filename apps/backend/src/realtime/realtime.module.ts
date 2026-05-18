import { Module } from '@nestjs/common';

import { AuthModule } from '../auth/auth.module';
import { RoomModule } from '../room/room.module';
import { ChatRateLimiter } from './chat-rate-limiter.service';
import { RealtimeGateway } from './realtime.gateway';
import { RoomFanoutService } from './room-fanout.service';

@Module({
  imports: [AuthModule, RoomModule],
  providers: [RealtimeGateway, RoomFanoutService, ChatRateLimiter],
  exports: [RealtimeGateway],
})
export class RealtimeModule {}
