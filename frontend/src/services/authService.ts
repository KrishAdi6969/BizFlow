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

export type LoginRequest = { email: string; password: string };
export type SignUpRequest = { fullName: string; email: string; password: string };
export type PasswordResetRequest = { email: string };
export type NewPasswordRequest = { password: string };

const FAKE_LATENCY_MS = 500;

/** Temporary helper simulating network round-trip while Spring Boot is being wired */
function notImplementedYet(_payload?: object): Promise<void> {
  return new Promise<void>(resolve => setTimeout(resolve, FAKE_LATENCY_MS));
}

export const authService = {
  /**
   * Authenticate user with email and password.
   * Target endpoint: POST /api/auth/login
   * Expected backend response: { token: string, user: { id, email, role, fullName } }
   */
  login: (request: LoginRequest): Promise<void> => notImplementedYet(request),

  /**
   * Register a new user account.
   * Target endpoint: POST /api/auth/signup
   * Expected backend response: { token: string, user: { id, email, role, fullName } }
   * Expected errors: 409 Conflict if email already exists
   */
  signUp: (request: SignUpRequest): Promise<void> => notImplementedYet(request),

  /**
   * Authenticate via Google OAuth 2.0.
   * Target endpoint: POST /api/auth/google
   * Flow: Google SDK retrieves ID token from device, sends to backend for validation.
   */
  signInWithGoogle: (): Promise<void> => notImplementedYet(),

  /**
   * Request a password reset email link.
   * Target endpoint: POST /api/auth/password-reset
   * Expected backend behavior: Sends email with reset token; returns 200 OK.
   */
  requestPasswordReset: (request: PasswordResetRequest): Promise<void> =>
    notImplementedYet(request),

  /**
   * Complete password reset with a new password.
   * Target endpoint: POST /api/auth/password-reset/confirm
   * Expected payload: { resetToken: string, newPassword: string }
   */
  resetPassword: (request: NewPasswordRequest): Promise<void> =>
    notImplementedYet(request),
};
