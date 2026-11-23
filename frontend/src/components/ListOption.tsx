import { Pressable, StyleSheet, Text } from 'react-native';
import { cardRadius, colors, fontSize, shadows, spacing } from '../theme';

type Props = {
  /** Text label for the option row. */
  title: string;
  /** Action triggered when the row is pressed. */
  onPress: () => void;
  /** Visual variant. 'danger' renders text in error color for destructive actions like logout. */
  variant?: 'default' | 'danger';
};

/**
 * Tappable elevated row with an indicator chevron (`›`), used in selection lists and settings menus.
 */
export function ListOption({ title, onPress, variant = 'default' }: Props) {
  const isDanger = variant === 'danger';

  return (
    <Pressable
      accessibilityRole="button"
      onPress={onPress}
      style={({ pressed }) => [styles.row, pressed && styles.pressed]}
    >
      <Text style={[styles.title, isDanger && styles.dangerText]}>{title}</Text>
      <Text style={[styles.chevron, isDanger && styles.dangerText]}>›</Text>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  row: {
    height: 54,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: spacing.lg,
    borderRadius: cardRadius,
    borderWidth: 1,
    borderColor: colors.borderLight,
    backgroundColor: colors.white,
    marginBottom: spacing.sm,
    ...shadows.card,
  },
  pressed: { opacity: 0.75 },
  title: { fontSize: fontSize.button, fontWeight: '500', color: colors.text },
  chevron: { fontSize: fontSize.title, color: colors.muted },
  dangerText: { color: colors.error },
});
