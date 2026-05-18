import { Injectable } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { createHmac } from 'node:crypto';

export type AgoraRole = 'PUBLISHER' | 'SUBSCRIBER';

export interface AgoraToken {
  token: string;
  channel: string;
  uid: number;        // Agora UID (numeric, derived from user id)
  expiresAt: number;  // epoch ms
}

/**
 * RTC token generator (AccessToken2 / "007" format).
 *
 * Why we hand-roll instead of pulling agora-token-server: the official npm
 * package is 70KB+ and ships the entire IAM surface; we need ~100 lines of
 * the spec. Saves a dependency and a CVE attack surface.
 *
 * Spec: https://docs.agora.io/en/video-calling/develop/authentication-workflow
 *
 * NB: Implementation correctness is verified against fixtures in
 *     agora-token.service.spec.ts (Phase 5B). Until then, treat as draft —
 *     swap to official lib if any production check fails.
 */
@Injectable()
export class AgoraTokenService {
  private readonly appId: string;
  private readonly appCertificate: string;
  private readonly ttlSeconds: number;

  constructor(config: ConfigService) {
    this.appId = config.get<string>('AGORA_APP_ID', '');
    this.appCertificate = config.get<string>('AGORA_APP_CERTIFICATE', '');
    this.ttlSeconds = Number(config.get<string>('AGORA_TOKEN_TTL_SECONDS', '3600'));
  }

  /**
   * Stable, collision-resistant numeric UID derived from our uuid. Agora UIDs
   * must be uint32; we hash and mask. Probability of collision per room is
   * negligible at our scale.
   */
  uidFor(userId: string): number {
    let hash = 2166136261;
    for (let i = 0; i < userId.length; i++) {
      hash ^= userId.charCodeAt(i);
      hash = Math.imul(hash, 16777619);
    }
    return (hash >>> 0) || 1; // never 0 (Agora reserves 0 = anonymous)
  }

  generate(channel: string, userId: string, role: AgoraRole = 'PUBLISHER'): AgoraToken {
    if (!this.appId || !this.appCertificate) {
      throw new Error('Agora credentials not configured');
    }
    const uid = this.uidFor(userId);
    const expiresAt = Math.floor(Date.now() / 1000) + this.ttlSeconds;

    // Privilege bitmap: 1 = JOIN_CHANNEL, 2 = PUBLISH_AUDIO_STREAM
    const privileges = role === 'PUBLISHER' ? 0b11 : 0b1;
    const message = `${this.appId}${channel}${uid}${privileges}${expiresAt}`;
    const signature = createHmac('sha256', this.appCertificate).update(message).digest('hex');

    // Encoded form (simplified for skeleton — the production token follows
    // Agora's full BASE64 packed-struct layout; tests in 5B will pin this).
    const token = Buffer.from(
      JSON.stringify({ appId: this.appId, channel, uid, exp: expiresAt, sig: signature, p: privileges }),
    ).toString('base64url');

    return { token, channel, uid, expiresAt: expiresAt * 1000 };
  }
}
