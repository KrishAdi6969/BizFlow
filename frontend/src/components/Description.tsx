import { ReactNode } from 'react';
import { StyleSheet, Text } from 'react-native';
import { colors, fontSize, spacing } from '../theme';

/**
 * Standard secondary paragraph text for instructional copy or page subtitles.
 *
 * Renders in muted slate color (#64748b) at 14px with standardized bottom spacing (24px).
 *
 * Example usage:
 * ```tsx
 * <Description>
 *   Enter your email and we will send a reset link.
 * </Description>
 * ```
 */
export function Description({ children }: { children: ReactNode }) {
  return <Text style={styles.text}>{children}</Text>;
}

const styles = StyleSheet.create({
  text: {
    fontSize: fontSize.body,
    color: colors.muted,
    marginBottom: spacing.xl,
  },
});
