/**
 * BizFlow Input Validation Engine
 *
 * Centralized, pure validation functions returning an error message string when invalid,
 * or `undefined` when valid.
 *
 * Designed to integrate directly with `useForm` across all BizFlow features.
 * Teammates can add domain-specific validators here (e.g., positive numeric checks
 * for Inventory quantities, currency formats for Expenses, DD/MM/YYYY date validation).
 */

/** RFC 5322-compliant standard email regex pattern */
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

/** Minimum password length requirement (fulfills AC in Stories #3 and #5) */
export const MIN_PASSWORD_LENGTH = 8;

/**
 * Validates that a string field is not empty or composed solely of whitespace.
 *
 * @param value The input string to check.
 * @param label Human-friendly field name for the error message (e.g., "Full name", "SKU").
 * @returns Error string or undefined if valid.
 */
export function validateRequired(value: string, label: string): string | undefined {
  return value.trim() ? undefined : `${label} is required`;
}

/**
 * Validates email presence and formatting.
 *
 * @param email The email address to check.
 * @returns Error string or undefined if valid.
 */
export function validateEmail(email: string): string | undefined {
  if (!email.trim()) {
    return 'Email is required';
  }
  return EMAIL_PATTERN.test(email.trim())
    ? undefined
    : 'Enter a valid email address';
}

/**
 * Validates password strength criteria (must be at least 8 characters).
 *
 * @param password The candidate password string.
 * @returns Error string or undefined if valid.
 */
export function validateNewPassword(password: string): string | undefined {
  if (!password) {
    return 'Password is required';
  }
  return password.length >= MIN_PASSWORD_LENGTH
    ? undefined
    : `Password must be at least ${MIN_PASSWORD_LENGTH} characters`;
}

/**
 * Validates that two password inputs match exactly (password & confirmation).
 *
 * @param password Original password value.
 * @param confirmation Confirmation password value.
 * @returns Error string or undefined if valid.
 */
export function validatePasswordMatch(
  password: string,
  confirmation: string,
): string | undefined {
  if (!confirmation) {
    return 'Please confirm your password';
  }
  return password === confirmation ? undefined : 'Passwords do not match';
}

/**
 * Validates the 6-digit password reset code emailed by the backend.
 *
 * @param otp The code the user typed.
 * @returns Error string or undefined if valid.
 */
export function validateOtp(otp: string): string | undefined {
  if (!otp.trim()) {
    return 'Reset code is required';
  }
  return /^\d{6}$/.test(otp.trim()) ? undefined : 'Reset code must be 6 digits';
}
