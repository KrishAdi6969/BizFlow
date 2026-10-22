import { Pressable, StyleSheet, Text } from 'react-native';
import { colors, radius } from '../theme';

type Props = {
  /** Text label for the option row. */
  title: string;
  /** Action triggered when the row is pressed. */
  onPress: () => void;
  /** Visual variant. 'danger' renders text in error color for destructive actions like logout. */
  variant?: 'default' | 'danger';
};

/**
 * Tappable full-width row with an indicator chevron (`›`), used in selection lists and settings menus.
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
    height: 52,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: 14,
    borderRadius: radius,
    backgroundColor: colors.inputBackground,
    marginBottom: 10,
  },
  pressed: { opacity: 0.7 },
  title: { fontSize: 15, fontWeight: '500', color: colors.text },
  chevron: { fontSize: 20, color: colors.muted },
  dangerText: { color: colors.error },
});
