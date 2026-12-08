import React from 'react';
import { TextField } from './TextField';

type Props = Omit<React.ComponentProps<typeof TextField>, 'label'>;

/**
 * Convenience wrapper around `TextField` preconfigured for email addresses.
 *
 * Automatically provides:
 * - Label: "Email"
 * - Placeholder: "name@example.com"
 * - `keyboardType="email-address"`
 * - `autoComplete="email"`
 * - `autoCapitalize="none"`
 *
 * Reusable across Login, Sign Up, Password Reset, and profile account updates.
 *
 * Example usage:
 * ```tsx
 * <EmailField
 *   value={email}
 *   onChangeText={setEmail}
 *   error={errors.email}
 * />
 * ```
 */
export function EmailField(props: Props) {
  return (
    <TextField
      label="Email"
      placeholder="name@example.com"
      keyboardType="email-address"
      autoComplete="email"
      {...props}
    />
  );
}
