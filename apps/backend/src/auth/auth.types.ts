/**
 * Reechi JWT payload. Keep this small — it's on the wire on every request.
 *
 * `sub` = our internal user id (uuid)
 * `fbu` = firebase uid (cached so we don't have to look it up to revoke)
 */
export interface ReechiJwtPayload {
  sub: string;
  fbu: string;
  username: string;
  iat?: number;
  exp?: number;
  iss?: string;
}

/** Shape attached to `req.user` after JwtAuthGuard succeeds. */
export interface AuthenticatedUser {
  id: string;
  firebaseUid: string;
  username: string;
}
