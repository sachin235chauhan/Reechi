import { Injectable, UnauthorizedException } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { PassportStrategy } from '@nestjs/passport';
import { ExtractJwt, Strategy } from 'passport-jwt';

import { PrismaService } from '../infra/prisma/prisma.service';
import { AuthenticatedUser, ReechiJwtPayload } from './auth.types';

@Injectable()
export class JwtStrategy extends PassportStrategy(Strategy, 'jwt') {
  constructor(config: ConfigService, private readonly prisma: PrismaService) {
    super({
      jwtFromRequest: ExtractJwt.fromAuthHeaderAsBearerToken(),
      ignoreExpiration: false,
      secretOrKey: config.getOrThrow<string>('JWT_SECRET'),
      issuer: 'reechi',
    });
  }

  async validate(payload: ReechiJwtPayload): Promise<AuthenticatedUser> {
    // Cheap existence check + ban gate. Skipped for the ws layer to keep
    // join-room latency low — that path checks `isBanned` at room.join time.
    const user = await this.prisma.user.findUnique({
      where: { id: payload.sub },
      select: { id: true, firebaseUid: true, username: true, isBanned: true },
    });
    if (!user || user.isBanned) {
      throw new UnauthorizedException();
    }
    return { id: user.id, firebaseUid: user.firebaseUid, username: user.username };
  }
}
