import { Injectable } from '@nestjs/common';
import { JwtService } from '@nestjs/jwt';

import { PrismaService } from '../infra/prisma/prisma.service';
import { ReechiJwtPayload } from './auth.types';
import { FirebaseAdminService } from './firebase-admin.service';

export interface AuthSession {
  jwt: string;
  expiresAt: number;
  user: {
    id: string;
    username: string;
    displayName: string;
    avatarUrl: string | null;
    language: string;
    level: number;
    xp: number;
  };
}

@Injectable()
export class AuthService {
  constructor(
    private readonly firebase: FirebaseAdminService,
    private readonly jwt: JwtService,
    private readonly prisma: PrismaService,
  ) {}

  /**
   * Trade a Firebase ID token for a Reechi JWT. Creates the user row on first
   * sight (lazy upsert) so onboarding can populate profile fields later.
   */
  async exchangeFirebaseToken(idToken: string): Promise<AuthSession> {
    const decoded = await this.firebase.verifyIdToken(idToken);

    const user = await this.prisma.user.upsert({
      where: { firebaseUid: decoded.uid },
      update: { phone: decoded.phone_number ?? undefined },
      create: {
        firebaseUid: decoded.uid,
        phone: decoded.phone_number ?? null,
        // Username is provisional — the onboarding step can claim a real one.
        username: `u_${decoded.uid.slice(0, 12)}`,
        displayName: decoded.name ?? 'New friend',
        avatarUrl: decoded.picture ?? null,
      },
      select: {
        id: true,
        firebaseUid: true,
        username: true,
        displayName: true,
        avatarUrl: true,
        language: true,
        level: true,
        xp: true,
      },
    });

    const payload: ReechiJwtPayload = {
      sub: user.id,
      fbu: user.firebaseUid,
      username: user.username,
    };
    const jwt = await this.jwt.signAsync(payload);
    const decodedJwt = this.jwt.decode(jwt) as { exp?: number } | null;

    return {
      jwt,
      expiresAt: (decodedJwt?.exp ?? 0) * 1000,
      user: {
        id: user.id,
        username: user.username,
        displayName: user.displayName,
        avatarUrl: user.avatarUrl,
        language: user.language,
        level: user.level,
        xp: user.xp,
      },
    };
  }

  /** Used by the WS gateway: validate a token without going through Passport. */
  async verifyJwt(token: string): Promise<ReechiJwtPayload> {
    return this.jwt.verifyAsync<ReechiJwtPayload>(token);
  }
}
