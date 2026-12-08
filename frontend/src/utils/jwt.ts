import { jwtDecode } from 'jwt-decode';

export interface DecodedJwt {
  sub?: string;
  iss?: string;
  iat?: number;
  exp?: number;
  [key: string]: unknown;
}

/**
 * Parses and returns the decoded payload object from a JWT token using standard jwt-decode package.
 */
export function decodeJwtPayload<T extends DecodedJwt = DecodedJwt>(token: string): T {
  return jwtDecode<T>(token);
}

/**
 * Checks whether a given JWT token has expired (with optional clock drift in seconds).
 */
export function isTokenExpired(token: string, clockSkewSeconds = 30): boolean {
  try {
    const payload = jwtDecode<DecodedJwt>(token);
    if (!payload.exp) {
      return false;
    }
    const currentTimeSeconds = Math.floor(Date.now() / 1000);
    return currentTimeSeconds >= payload.exp - clockSkewSeconds;
  } catch {
    return true;
  }
}
