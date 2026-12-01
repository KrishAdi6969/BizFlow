import { Platform } from 'react-native';
import AsyncStorage from '@react-native-async-storage/async-storage';
import { BIZ_URL } from '@env';
import { decodeJwtPayload, DecodedJwt } from '../../utils/jwt';
import { ENDPOINTS } from '../../config/endpoints';
import {
  GOOGLE_SIGN_IN_FAILED_MESSAGE,
  requestGoogleCredential,
  signOutOfGoogle,
} from './googleSignIn';
import {
  AuthSession,
  GoogleAuthSession,
  LoginRequest,
  NewPasswordRequest,
  PasswordResetRequest,
  SignUpRequest,
} from './type';

/**
 * Gets API base URL from .env (backend runs on port 9090).
 * On Android emulator, change localhost to 10.0.2.2 so it connects.
 */
export function getApiBaseUrl(): string {
  let url = (BIZ_URL || "http://localhost:9090").trim();
  url = url.replace(/\/+$/, '');

  if (Platform.OS === 'android') {
    url = url
      .replace('://localhost', '://10.0.2.2')
      .replace('://127.0.0.1', '://10.0.2.2');
  }

  return url;
}

export const API_BASE_URL = getApiBaseUrl();

const NETWORK_ERROR_MESSAGE =
  "Couldn't reach the server. Check your connection and try again.";

const STORAGE_KEYS = {
  TOKEN: '@bizflow_token',
  BUSINESS_ID: '@bizflow_business_id',
  USER: '@bizflow_user',
};

/**
 * Extracts error message from response.
 * Backend sends errors as { errorMessage: "..." } instead of { message: "..." }.
 */
async function parseErrorMessage(response: Response, defaultMessage: string): Promise<string> {
  try {
    const text = await response.text();
    if (!text || text.trim().length === 0) {
      return defaultMessage;
    }
    try {
      const json = JSON.parse(text);
      if (typeof json.errorMessage === 'string' && json.errorMessage.trim()) {
        return json.errorMessage;
      }
      if (typeof json.message === 'string' && json.message.trim()) {
        return json.message;
      }
    } catch {
      if (text.length < 200) {
        return text;
      }
    }
  } catch {
    // Use the default message when the server body cannot be read.
    return defaultMessage;
  }
  return defaultMessage;
}

/**
 * Builds a session from a successful login response (POST /auth/login or /auth/google).
 * The body may be a plain-text token or JSON with `accessToken` or `token`.
 * Backend puts the email in the token's "sub" claim and the businessId in "iss".
 */
async function sessionFromTokenResponse(
  response: Response,
  fallbackEmail: string,
): Promise<AuthSession> {
  const responseText = await response.text();
  let token = responseText.trim();

  try {
    const parsed = JSON.parse(responseText);
    if (typeof parsed === 'string') {
      token = parsed;
    } else if (parsed && typeof parsed.accessToken === 'string') {
      token = parsed.accessToken;
    } else if (parsed && typeof parsed.token === 'string') {
      token = parsed.token;
    }
  } catch {
    // Older servers return the token as plain text.
    token = responseText.trim();
  }

  const payload = decodeJwtPayload<DecodedJwt>(token);
  return {
    token,
    email: payload.sub || fallbackEmail,
    businessId: payload.iss ? String(payload.iss) : '',
  };
}

/**
 * Trades a Google ID token for a BizFlow session (POST /api/v1/auth/google).
 */
async function exchangeGoogleIdToken(
  idToken: string,
  fallbackEmail: string,
): Promise<AuthSession> {
  const endpointUrl = `${API_BASE_URL}/api/v1/${ENDPOINTS.auth.loginWithGoogle.url}`;
  let response: Response;
  try {
    response = await fetch(endpointUrl, {
      method: ENDPOINTS.auth.loginWithGoogle.method,
      headers: {
        'Content-Type': 'application/json',
        Accept: 'application/json',
      },
      body: JSON.stringify({ idToken }),
    });
  } catch {
    throw new Error(NETWORK_ERROR_MESSAGE);
  }

  if (!response.ok) {
    const message = await parseErrorMessage(response, GOOGLE_SIGN_IN_FAILED_MESSAGE);
    throw new Error(message);
  }

  return sessionFromTokenResponse(response, fallbackEmail);
}

export const authService = {
  /**
   * Authenticate user with email and password:
   * Target endpoint: POST /api/v1/auth/login
   */
  login: async (request: LoginRequest): Promise<AuthSession> => {
    const endpointUrl = `${API_BASE_URL}/api/v1/${ENDPOINTS.auth.loginWithEmailAndPassword.url}`;
    const response = await fetch(endpointUrl, {
      method: ENDPOINTS.auth.loginWithEmailAndPassword.method,
      headers: {
        'Content-Type': 'application/json',
        Accept: 'text/plain, application/json, */*',
      },
      body: JSON.stringify({
        email: request.email.trim(),
        password: request.password,
      }),
    });

    if (!response.ok) {
      const message = await parseErrorMessage(response, 'Invalid email or password.');
      throw new Error(message);
    }

    return sessionFromTokenResponse(response, request.email.trim());
  },

  /**
   * Register a new user account (POST /api/v1/auth/signup).
   */
  signUp: async (request: SignUpRequest): Promise<void> => {
    const endpointUrl = `${API_BASE_URL}/api/v1/${ENDPOINTS.auth.signUp.url}`;
    const response = await fetch(endpointUrl, {
      method: ENDPOINTS.auth.signUp.method,
      headers: {
        'Content-Type': 'application/json',
        Accept: 'application/json, text/plain, */*',
      },
      body: JSON.stringify({
        firstName: request.firstName.trim(),
        lastName: request.lastName.trim(),
        email: request.email.trim(),
        password: request.password,
        confirmPassword: request.confirmPassword,
      }),
    });

    if (!response.ok) {
      const message = await parseErrorMessage(
        response,
        'Failed to create account. Please check your details.',
      );
      throw new Error(message);
    }
  },

  /**
   * Helper to retrieve currently stored token and business ID for API requests.
   */
  getStoredSession: async (): Promise<{ token: string | null; businessId: string | null }> => {
    try {
      const [token, businessId] = await Promise.all([
        AsyncStorage.getItem(STORAGE_KEYS.TOKEN),
        AsyncStorage.getItem(STORAGE_KEYS.BUSINESS_ID),
      ]);
      return { token, businessId };
    } catch {
      return { token: null, businessId: null };
    }
  },

  /**
   * Helper to make API calls with the JWT token.
   * Note: Backend also needs the BUSINESS_ID header alongside the token.
   */
  authenticatedFetch: async (
    endpoint: string,
    options: RequestInit = {},
  ): Promise<Response> => {
    const { token, businessId } = await authService.getStoredSession();
    const headers: Record<string, string> = {
      ...(options.body instanceof FormData ? {} : { 'Content-Type': 'application/json' }),
      ...((options.headers as Record<string, string>) || {}),
    };

    if (token) {
      headers.Authorization = `Bearer ${token}`;
    }
    if (businessId) {
      headers.BUSINESS_ID = businessId;
    }

    const url = endpoint.startsWith('http') ? endpoint : `${API_BASE_URL}${endpoint}`;
    return fetch(url, {
      ...options,
      headers,
    });
  },

  /**
   * Sign in with the native Google account picker, then exchange the Google ID token
   * for a BizFlow session (POST /api/v1/auth/google).
   * Resolves to `null` if the user cancels the picker.
   *
   * The device's Google session is not reused after the exchange, so it is signed out
   * either way: on failure this makes a retry show the account picker again.
   */
  signInWithGoogle: async (): Promise<GoogleAuthSession | null> => {
    const credential = await requestGoogleCredential();
    if (!credential) {
      return null;
    }

    try {
      const session = await exchangeGoogleIdToken(credential.idToken, credential.email);
      return { ...session, fullName: credential.fullName };
    } finally {
      await signOutOfGoogle();
    }
  },

  /**
   * Clears the device's Google sign-in so the account picker shows next time.
   * Best effort: never throws.
   */
  signOutOfGoogle: (): Promise<void> => signOutOfGoogle(),

  /**
   * Email a 6-digit reset code (POST /api/v1/auth/password/forgot).
   * Backend answers 202 whether or not the account exists.
   */
  requestPasswordReset: async (request: PasswordResetRequest): Promise<void> => {
    const endpointUrl = `${API_BASE_URL}/api/v1/${ENDPOINTS.auth.forgotPassword.url}`;
    const response = await fetch(endpointUrl, {
      method: ENDPOINTS.auth.forgotPassword.method,
      headers: {
        'Content-Type': 'application/json',
        Accept: 'text/plain, application/json, */*',
      },
      body: JSON.stringify({ email: request.email.trim() }),
    });

    if (!response.ok) {
      const message = await parseErrorMessage(
        response,
        'Could not send a reset code. Please try again.',
      );
      throw new Error(message);
    }
  },

  /**
   * Set a new password using the emailed code (POST /api/v1/auth/password/reset).
   */
  resetPassword: async (request: NewPasswordRequest): Promise<void> => {
    const endpointUrl = `${API_BASE_URL}/api/v1/${ENDPOINTS.auth.resetPassword.url}`;
    const response = await fetch(endpointUrl, {
      method: ENDPOINTS.auth.resetPassword.method,
      headers: {
        'Content-Type': 'application/json',
        Accept: 'text/plain, application/json, */*',
      },
      body: JSON.stringify({
        email: request.email.trim(),
        otp: request.otp.trim(),
        password: request.password,
        confirmPassword: request.confirmPassword,
      }),
    });

    if (!response.ok) {
      const message = await parseErrorMessage(
        response,
        'Could not reset your password. Please try again.',
      );
      throw new Error(message);
    }
  },
};
