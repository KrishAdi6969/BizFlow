import { decodeJwtPayload, isTokenExpired } from '../jwt';

describe('jwt utils', () => {
  it('correctly parses payload from standard JWT using jwt-decode', () => {
    // Header: {"alg":"HS512"} -> eyJhbGciOiJIUzUxMiJ9
    // Payload: {"sub":"alice@bizflow.com","iss":"42","iat":1700000000,"exp":1700000900} ->
    // eyJzdWIiOiJhbGljZUBiaXpmbG93LmNvbSIsImlzcyI6IjQyIiwiaWF0IjoxNzAwMDAwMDAwLCJleHAiOjE3MDAwMDA5MDB9
    const token =
      'eyJhbGciOiJIUzUxMiJ9.eyJzdWIiOiJhbGljZUBiaXpmbG93LmNvbSIsImlzcyI6IjQyIiwiaWF0IjoxNzAwMDAwMDAwLCJleHAiOjE3MDAwMDA5MDB9.fake_sig';

    const decoded = decodeJwtPayload(token);
    expect(decoded.sub).toBe('alice@bizflow.com');
    expect(decoded.iss).toBe('42');
    expect(decoded.exp).toBe(1700000900);
  });

  it('correctly detects token expiration', () => {
    const expiredToken = 'header.eyJleHAiOjEwMDAwfQ.sig';
    const validToken = 'header.eyJleHAiOjQxMDI0NDQ4MDB9.sig';

    expect(isTokenExpired(expiredToken)).toBe(true);
    expect(isTokenExpired(validToken)).toBe(false);
  });

  it('throws on invalid token format', () => {
    expect(() => decodeJwtPayload('invalid-string')).toThrow();
  });
});
