import { Module } from '@nestjs/common';

import { AuthModule } from '../auth/auth.module';
import { AgoraTokenService } from '../voice/agora-token.service';
import { RoomController } from './room.controller';
import { RoomService } from './room.service';

@Module({
  imports: [AuthModule],
  controllers: [RoomController],
  providers: [RoomService, AgoraTokenService],
  exports: [RoomService, AgoraTokenService],
})
export class RoomModule {}
