import { Pressable, StyleSheet, Text } from 'react-native';
import { colors, radius } from '../theme';

type Props = {
  /** Text label for the option row (e.g. account email, settings option, report filter). */
  title: string;
  /** Action triggered when the row is pressed. */
  onPress: () => void;
};

/**
 * Tappable full-width row with an indicator chevron (`›`).
 *
 * Used in:
 * - Google Sign-Up account selection list (from Figma `SignUpGoogle.txt`)
 * - Settings menu options (Account Settings, Change Avatar, etc.)
 * - Category/Location selectors in Inventory or Expense filters
 *
 * Example usage:
 * ```tsx
 * <ListOption
 *   title="Warehouse A (Halifax)"
 *   onPress={() => selectLocation('Halifax')}
 * />
 * ```
 */
export function ListOption({ title, onPress }: Props) {
  return (
    <Pressable
      accessibilityRole="button"
      onPress={onPress}
      style={({ pressed }) => [styles.row, pressed && styles.pressed]}
    >
      <Text style={styles.title}>{title}</Text>
      <Text style={styles.chevron}>›</Text>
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
});
