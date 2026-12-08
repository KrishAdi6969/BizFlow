import { StyleSheet, Text, View } from 'react-native';
import { colors, radius, spacing } from '../theme';

type Props = {
  /** The message text to display inside the banner alert. */
  message: string;
  /**
   * Alert type styling:
   * - `'error'`: Red background (#fef2f2) and red text (#dc2626) for API errors, validation failures
   * - `'success'`: Teal background (#ccfbf1) and teal text (#0f766e) for successful transactions/confirmations
   */
  variant: 'error' | 'success';
};

/**
 * Standard status banner for feedback and alerts across BizFlow.
 *
 * Configured with `accessibilityRole="alert"` to notify screen readers when rendered.
 * Matches the error banner ("Invalid email or password.") and success banner
 * ("If an account exists, a link was sent.") from the Figma mockups.
 *
 * Example usage:
 * ```tsx
 * // Showing an API error on form submit
 * {errorMessage && <Banner message={errorMessage} variant="error" />}
 *
 * // Showing an inventory update confirmation
 * {saved && <Banner message="Stock quantity successfully adjusted." variant="success" />}
 * ```
 */
export function Banner({ message, variant }: Props) {
  const isError = variant === 'error';

  return (
    <View
      accessibilityRole="alert"
      style={[styles.box, isError ? styles.errorBox : styles.successBox]}
    >
      <Text style={[styles.text, isError ? styles.errorText : styles.successText]}>
        {message}
      </Text>
    </View>
  );
}

const styles = StyleSheet.create({
  box: {
    minHeight: 42,
    justifyContent: 'center',
    paddingHorizontal: 14,
    paddingVertical: spacing.sm,
    borderRadius: radius,
    marginVertical: spacing.md,
  },
  errorBox: { backgroundColor: colors.errorLight },
  successBox: { backgroundColor: colors.primaryLight },
  text: { fontSize: 13, fontWeight: '500' },
  errorText: { color: colors.error },
  successText: { color: colors.primary },
});
