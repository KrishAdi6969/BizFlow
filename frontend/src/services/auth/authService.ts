/**
 * BizFlow Authentication Service
 *
 * Provides the API contract and abstraction layer for all authentication operations.
 *
 * HOW TO WIRE TO SPRING BOOT BACKEND:
 * 1. Base URL configuration:
 *    - iOS Simulator: http://localhost:8080
 *    - Android Emulator: http://10.0.2.2:8080 (maps to host localhost)
 *    - Production/Staging: set via environment variable (e.g. process.env.API_URL)
 *
 * 2. Error handling convention:
 *    - When the backend returns 4xx/5xx responses (e.g. 401 Unauthorized for bad password,
 *      or 409 Conflict if email is already registered), throw a standard `Error` containing
 *      the user-facing error message (e.g. `throw new Error('Invalid email or password.')`).
 *    - The `useSubmit` / `useForm` hooks automatically catch thrown errors and display
 *      `error.message` in the `<Banner variant="error" />` component on screen.
 *
 * 3. Token persistence:
 *    - On successful login/signup, extract the JWT token or session cookie from response
 *      and persist it (e.g. using Keychain/EncryptedSharedPreferences or AsyncStorage),
 *      then notify `AuthContext.signIn()`.
 */
import {ENDPOINTS} from "../../config/endpoints";
import {LoginRequest, NewPasswordRequest, PasswordResetRequest, SignUpRequest} from "./type";
import axios from "axios";
import Config from 'react-native-config';

const FAKE_LATENCY_MS = 500;

const baseURL: string|undefined = Config.BIZ_FLOW_BASE_URL?.trim();
const version: string|undefined = Config.BIZ_FLOW_API_VERSION?.trim()
if (!baseURL || !version) {
  throw new Error(
    'BIZ_FLOW_BASE_URL or BIZ_FLOW_API_VERSION is not set — rebuild the app so react-native-config picks up .env',
  );
}

const API = axios.create({
  baseURL: baseURL + version,
  headers: {
    'Content-Type': 'application/json',
    Accept: 'application/json',
  },
});

API.interceptors.response.use(
    success => success.data,
    error => {
      let message = error.response.data.message;

      if (error.response && error.response.status === 400) {
        message = `Invalid input.\n${message}`;
      }
      if (error.response && error.response.status === 401) {
        message = `Login session expired. Please login again.\n${message}`;
      }
      if (error.response && error.response.status === 403) {
        message = `Login to access this page.\n${message}`;
      }
      if (error.response && error.response.status === 409) {
        message = `Invalid input. ${message}`;
      }
      if (error.response && error.response.status === 500) {
        message = `Kindly contact administrator.\n${message}`;
      }

      const apiError = new Error(message) as Error & {
        status?: number;
        originalError?: unknown;
      };
      apiError.status = error.response.status;
      apiError.originalError = error;
      return Promise.reject(apiError);
    }
);

/**
 * Authenticate user with email and password.
 * Target endpoint: POST /api/v1/auth/login
 * Expected backend response: { token: string, user: { id, email, role, fullName } }
 */
const login = async (request: LoginRequest): Promise<void> => {
  if (Config.BIZ_FLOW_MOCK === "true") {
    notImplementedYet(request);
  }
  let loginEndpoint= ENDPOINTS.auth.loginWithEmailAndPassword;
  return await API.post(loginEndpoint.url, request)
}

/**
 * Register a new user account.
 * Target endpoint: POST /api/v1/auth/signup
 * Expected backend response: { token: string, user: { id, email, role, fullName } }
 * Expected errors: 409 Conflict if email already exists
 */
const signUp = async (request: SignUpRequest): Promise<void> => {
  if (Config.BIZ_FLOW_MOCK === 'true') {
    notImplementedYet(request);
  }
  let signUpEndpoint = ENDPOINTS.auth.signUp;
  return await API.post(signUpEndpoint.url, request);
}

/**
 * Authenticate via Google OAuth 2.0.
 * Target endpoint: POST /api/v1/auth/google
 * Flow: Google SDK retrieves ID token from device, sends to backend for validation.
 */
const signInWithGoogle = async (): Promise<void> => {
  if (Config.BIZ_FLOW_MOCK === 'true') {
    notImplementedYet();
  }
  return new Promise(resolve => setTimeout(resolve, FAKE_LATENCY_MS));
}

/**
 * Request a password reset email link.
 * Target endpoint: POST /api/v1/auth/password-reset
 * Expected backend behavior: Sends email with reset token; returns 200 OK.
 */
const requestPasswordReset = async (request: PasswordResetRequest): Promise<void> => {
  if (Config.BIZ_FLOW_MOCK === 'true') {
    notImplementedYet();
  }
  return new Promise(resolve => setTimeout(resolve, FAKE_LATENCY_MS));}

/**
 * Complete password reset with a new password.
 * Target endpoint: POST /api/v1/auth/password-reset/confirm
 * Expected payload: { resetToken: string, newPassword: string }
 */
const resetPassword = async (request: NewPasswordRequest): Promise<void> => {
  if (Config.BIZ_FLOW_MOCK === 'true') {
    notImplementedYet();
  }
  return new Promise(resolve => setTimeout(resolve, FAKE_LATENCY_MS));}

/** Temporary helper simulating network round-trip while Spring Boot is being wired */
function notImplementedYet(_payload?: object): Promise<void> {
  return new Promise<void>(resolve => setTimeout(resolve, FAKE_LATENCY_MS));
}


export const authService = {
  login: (request: LoginRequest): Promise<void> => login(request),
  signUp: (request: SignUpRequest): Promise<void> => signUp(request),
  signInWithGoogle: (): Promise<void> => signInWithGoogle(),
  requestPasswordReset: (request: PasswordResetRequest): Promise<void> =>
    requestPasswordReset(request),
  resetPassword: (request: NewPasswordRequest): Promise<void> =>
    resetPassword(request),
};
