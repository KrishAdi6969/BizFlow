import { authService, API_BASE_URL } from '../authService';
import AsyncStorage from '@react-native-async-storage/async-storage';

describe('authService', () => {
  const originalFetch = (globalThis as unknown as { fetch: typeof fetch }).fetch;

  beforeEach(() => {
    jest.clearAllMocks();
  });

  afterEach(() => {
    (globalThis as unknown as { fetch: typeof fetch }).fetch = originalFetch;
  });

  it('login successfully authenticates and decodes JWT session', async () => {
    // Header: {"alg":"HS512"} -> eyJhbGciOiJIUzUxMiJ9
    // Payload: {"sub":"test@bizflow.com","iss":"15","exp":2000000000} -> eyJzdWIiOiJ0ZXN0QGJpemZsb3cuY29tIiwiaXNzIjoiMTUiLCJleHAiOjIwMDAwMDAwMDB9
    const token =
      'eyJhbGciOiJIUzUxMiJ9.eyJzdWIiOiJ0ZXN0QGJpemZsb3cuY29tIiwiaXNzIjoiMTUiLCJleHAiOjIwMDAwMDAwMDB9.fake_sig';

    const mockFetch = jest.fn().mockResolvedValue({
      ok: true,
      text: jest.fn().mockResolvedValue(token),
    } as unknown as Response);
    (globalThis as unknown as { fetch: unknown }).fetch = mockFetch;

    const session = await authService.login({
      email: 'test@bizflow.com',
      password: 'password123',
    });

    expect(mockFetch).toHaveBeenCalledWith(
      `${API_BASE_URL}/api/v1/auth/login`,
      expect.objectContaining({
        method: 'POST',
        headers: expect.objectContaining({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ email: 'test@bizflow.com', password: 'password123' }),
      }),
    );
    expect(session.token).toBe(token);
    expect(session.email).toBe('test@bizflow.com');
    expect(session.businessId).toBe('15');
  });

  it('login throws friendly error when server returns error response', async () => {
    const mockFetch = jest.fn().mockResolvedValue({
      ok: false,
      status: 400,
      text: jest.fn().mockResolvedValue(
        JSON.stringify({ errorCode: 400, errorMessage: 'Invalid Email or Password' }),
      ),
    } as unknown as Response);
    (globalThis as unknown as { fetch: unknown }).fetch = mockFetch;

    await expect(
      authService.login({ email: 'bad@bizflow.com', password: 'wrong' }),
    ).rejects.toThrow('Invalid Email or Password');
  });

  it('signUp calls endpoint successfully', async () => {
    const mockFetch = jest.fn().mockResolvedValue({
      ok: true,
      text: jest.fn().mockResolvedValue(''),
    } as unknown as Response);
    (globalThis as unknown as { fetch: unknown }).fetch = mockFetch;

    await authService.signUp({
      firstName: 'Alice',
      lastName: 'Smith',
      email: 'alice@bizflow.com',
      password: 'Passw0rd!',
      confirmPassword: 'Passw0rd!',
    });

    expect(mockFetch).toHaveBeenCalledWith(
      `${API_BASE_URL}/api/v1/auth/signup`,
      expect.objectContaining({
        method: 'POST',
        headers: expect.objectContaining({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({
          firstName: 'Alice',
          lastName: 'Smith',
          email: 'alice@bizflow.com',
          password: 'Passw0rd!',
          confirmPassword: 'Passw0rd!',
        }),
      }),
    );
  });

  it('signUp throws friendly error when server fails', async () => {
    const mockFetch = jest.fn().mockResolvedValue({
      ok: false,
      status: 400,
      text: jest.fn().mockResolvedValue(
        JSON.stringify({ errorCode: 400, errorMessage: 'Email already registered' }),
      ),
    } as unknown as Response);
    (globalThis as unknown as { fetch: unknown }).fetch = mockFetch;

    await expect(
      authService.signUp({
        firstName: 'Alice',
        lastName: 'Smith',
        email: 'alice@bizflow.com',
        password: 'Passw0rd!',
        confirmPassword: 'Passw0rd!',
      }),
    ).rejects.toThrow('Email already registered');
  });

  it('requestPasswordReset posts the trimmed email to the forgot endpoint', async () => {
    const mockFetch = jest.fn().mockResolvedValue({
      ok: true,
      status: 202,
      text: jest.fn().mockResolvedValue('If an account exists...'),
    } as unknown as Response);
    (globalThis as unknown as { fetch: unknown }).fetch = mockFetch;

    await authService.requestPasswordReset({ email: ' alice@bizflow.com ' });

    expect(mockFetch).toHaveBeenCalledWith(
      `${API_BASE_URL}/api/v1/auth/password/forgot`,
      expect.objectContaining({
        method: 'POST',
        headers: expect.objectContaining({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ email: 'alice@bizflow.com' }),
      }),
    );
  });

  it('requestPasswordReset surfaces the rate limit message', async () => {
    const mockFetch = jest.fn().mockResolvedValue({
      ok: false,
      status: 429,
      text: jest.fn().mockResolvedValue(
        JSON.stringify({ errorCode: 429, errorMessage: 'Too many requests' }),
      ),
    } as unknown as Response);
    (globalThis as unknown as { fetch: unknown }).fetch = mockFetch;

    await expect(
      authService.requestPasswordReset({ email: 'alice@bizflow.com' }),
    ).rejects.toThrow('Too many requests');
  });

  it('resetPassword posts email, code and both passwords to the reset endpoint', async () => {
    const mockFetch = jest.fn().mockResolvedValue({
      ok: true,
      text: jest.fn().mockResolvedValue('Your password has been reset.'),
    } as unknown as Response);
    (globalThis as unknown as { fetch: unknown }).fetch = mockFetch;

    await authService.resetPassword({
      email: 'alice@bizflow.com',
      otp: ' 012345 ',
      password: 'NewPassw0rd!',
      confirmPassword: 'NewPassw0rd!',
    });

    expect(mockFetch).toHaveBeenCalledWith(
      `${API_BASE_URL}/api/v1/auth/password/reset`,
      expect.objectContaining({
        method: 'POST',
        headers: expect.objectContaining({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({
          email: 'alice@bizflow.com',
          otp: '012345',
          password: 'NewPassw0rd!',
          confirmPassword: 'NewPassw0rd!',
        }),
      }),
    );
  });

  it('resetPassword throws the backend message when the code is rejected', async () => {
    const mockFetch = jest.fn().mockResolvedValue({
      ok: false,
      status: 400,
      text: jest.fn().mockResolvedValue(
        JSON.stringify({ errorCode: 400, errorMessage: 'The reset code is incorrect or has expired.' }),
      ),
    } as unknown as Response);
    (globalThis as unknown as { fetch: unknown }).fetch = mockFetch;

    await expect(
      authService.resetPassword({
        email: 'alice@bizflow.com',
        otp: '000000',
        password: 'NewPassw0rd!',
        confirmPassword: 'NewPassw0rd!',
      }),
    ).rejects.toThrow('The reset code is incorrect or has expired.');
  });

  it('authenticatedFetch includes both Bearer token and BUSINESS_ID headers', async () => {
    (AsyncStorage.getItem as jest.Mock).mockImplementation(async (key: string) => {
      if (key === '@bizflow_token') {
        return 'mock.jwt.token';
      }
      if (key === '@bizflow_business_id') {
        return '25';
      }
      return null;
    });

    const mockFetch = jest.fn().mockResolvedValue({
      ok: true,
      json: jest.fn().mockResolvedValue([]),
    } as unknown as Response);
    (globalThis as unknown as { fetch: unknown }).fetch = mockFetch;

    await authService.authenticatedFetch('/api/equipment');

    expect(mockFetch).toHaveBeenCalledWith(
      `${API_BASE_URL}/api/equipment`,
      expect.objectContaining({
        headers: expect.objectContaining({
          Authorization: 'Bearer mock.jwt.token',
          BUSINESS_ID: '25',
        }),
      }),
    );
  });

  it('normalizes base URL without trailing slash', () => {
    expect(API_BASE_URL.endsWith('/')).toBe(false);
  });
});
