// src/components/DetailRow.tsx
import { StyleSheet, Text, View } from 'react-native';
import { colors, fontSize, spacing } from '../theme';

type Props = {
  /** Small muted caption above the value (e.g. "SKU", "Location"). */
  label: string;
  /** The value shown under the label. */
  value: string;
  /** Renders the value in the warning color (e.g. low stock quantity). */
  warning?: boolean;
};

/**
 * Read-only label/value pair with a bottom divider, for detail screens.
 *
 * Example usage:
 * ```tsx
 * <DetailRow label="Quantity" value="3 kg" warning />
 * ```
 */
export function DetailRow({ label, value, warning }: Props) {
  return (
    <View
      accessible
      accessibilityLabel={`${label}: ${value}`}
      style={styles.row}
    >
      <Text style={styles.label}>{label}</Text>
      <Text style={[styles.value, warning && styles.warning]}>{value}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  row: {
    paddingVertical: spacing.sm,
    borderBottomWidth: 1,
    borderBottomColor: colors.border,
  },
  label: { fontSize: fontSize.small, color: colors.muted },
  value: {
    marginTop: 2,
    fontSize: fontSize.body,
    fontWeight: '500',
    color: colors.text,
  },
  warning: { color: colors.warning },
});