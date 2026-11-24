import { StyleSheet, Text, View } from 'react-native';
import { colors, fontSize, spacing } from '../theme';

/**
 * Horizontal "or" separator between alternative sign-in options
 * (e.g. the email/password form and "Continue with Google").
 */
export function OrDivider() {
  return (
    <View style={styles.row} accessibilityElementsHidden importantForAccessibility="no-hide-descendants">
      <View style={styles.line} />
      <Text style={styles.text}>or</Text>
      <View style={styles.line} />
    </View>
  );
}

const styles = StyleSheet.create({
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.md,
    marginVertical: spacing.xs,
  },
  line: { flex: 1, height: StyleSheet.hairlineWidth, backgroundColor: colors.border },
  text: { color: colors.muted, fontSize: fontSize.small },
});
