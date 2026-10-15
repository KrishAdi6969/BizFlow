import { StyleProp, StyleSheet, Text, TextStyle } from 'react-native';
import { colors } from '../theme';

type Props = {
  /** The clickable anchor text to display. */
  title: string;
  /** Navigation or interaction handler executed on press. */
  onPress: () => void;
  /** Optional custom styles (e.g. alignment, custom font size). */
  style?: StyleProp<TextStyle>;
};

/**
 * Reusable pressable text link styled with brand teal color and accessible link role.
 *
 * Used for in-page navigation switches such as:
 * - "Forgot password?"
 * - "No account? Sign up"
 * - "Already have an account? Log in"
 * - "Received a reset link? Set new password"
 *
 * Example usage:
 * ```tsx
 * <TextLink
 *   title="View audit history"
 *   onPress={() => navigation.navigate('AuditHistory')}
 * />
 * ```
 */
export function TextLink({ title, onPress, style }: Props) {
  return (
    <Text accessibilityRole="link" onPress={onPress} style={[styles.link, style]}>
      {title}
    </Text>
  );
}

const styles = StyleSheet.create({
  link: { fontSize: 13, fontWeight: '500', color: colors.primary },
});
