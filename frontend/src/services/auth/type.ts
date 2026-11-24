export type LoginRequest = { email: string; password: string };

export type SignUpRequest = {
  firstName: string;
  lastName: string;
  email: string;
  password: string;
  confirmPassword: string;
};

export type PasswordResetRequest = { email: string };

export type NewPasswordRequest = {
  email: string;
  otp: string;
  password: string;
  confirmPassword: string;
};

export type AuthSession = {
  token: string;
  email: string;
  businessId: string;
};

/** Google sign-in also knows the account's display name, which the token doesn't carry. */
export type GoogleAuthSession = AuthSession & { fullName: string | null };
