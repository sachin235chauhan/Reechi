import { Injectable, Logger, UnauthorizedException } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { App, cert, getApps, initializeApp } from 'firebase-admin/app';
import { DecodedIdToken, getAuth } from 'firebase-admin/auth';

/**
 * Verifies Firebase ID tokens from the client. We use Firebase only as the
 * primary-auth provider (phone OTP / Google / Apple); after exchange the
 * client gets a Reechi-issued JWT for everything else.
 */
@Injectable()
export class FirebaseAdminService {
  private readonly logger = new Logger(FirebaseAdminService.name);
  private readonly app: App;

  constructor(config: ConfigService) {
    const projectId = config.get<string>('FIREBASE_PROJECT_ID');
    const clientEmail = config.get<string>('FIREBASE_CLIENT_EMAIL');
    const privateKey = config.get<string>('FIREBASE_PRIVATE_KEY');

    if (!projectId || !clientEmail || !privateKey) {
      this.logger.warn(
        'Firebase admin not configured — /auth/firebase-exchange will reject all tokens',
      );
      this.app = undefined as unknown as App;
      return;
    }

    this.app =
      getApps()[0] ??
      initializeApp({
        credential: cert({
          projectId,
          clientEmail,
          // Private keys in env are commonly escaped as \n — undo that.
          privateKey: privateKey.replace(/\\n/g, '\n'),
        }),
      });
  }

  async verifyIdToken(idToken: string): Promise<DecodedIdToken> {
    if (!this.app) {
      throw new UnauthorizedException('Auth not configured');
    }
    try {
      return await getAuth(this.app).verifyIdToken(idToken, /* checkRevoked */ true);
    } catch (err) {
      this.logger.warn(`Firebase token verification failed: ${(err as Error).message}`);
      throw new UnauthorizedException('Invalid Firebase ID token');
    }
  }
}
