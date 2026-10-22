export type LoginRequest = { email: string; password: string };
export type SignUpRequest = { firstName: string; lastName: string; email: string; password: string; confirmPassword: string };
export type PasswordResetRequest = { email: string };
export type NewPasswordRequest = { password: string };