// src/components/InventoryRow.tsx
import { Pressable, StyleSheet, Text } from 'react-native';
import { cardRadius, colors, fontSize, shadows, spacing } from '../theme';

type Props = {
  name: string;
  quantity: number | string;
  low?: boolean;
  onPress?: () => void;
};

export function InventoryRow({ name, quantity, low, onPress }: Props) {
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={`${name}, ${quantity}${low ? ', low stock' : ''}`}
      onPress={onPress}
      style={({ pressed }) => [styles.row, low && styles.low, pressed && styles.pressed]}
    >
      <Text style={styles.name}>{name}</Text>
      <Text style={[styles.quantity, low && styles.lowQuantity]}>{quantity}</Text>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  row: {
    minHeight: 54,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: spacing.sm,
    paddingVertical: spacing.md,
    paddingHorizontal: spacing.md,
    borderWidth: 1,
    borderColor: colors.borderLight,
    borderRadius: cardRadius,
    backgroundColor: colors.white,
    ...shadows.card,
  },
  low: {
    backgroundColor: colors.warningLight,
    borderColor: colors.warning,
  },
  pressed: { opacity: 0.75 },
  // Allow long item names to wrap cleanly inside 2-column tablet cards.
  name: { flexShrink: 1, fontSize: fontSize.body, fontWeight: '500', color: colors.text },
  quantity: { fontSize: fontSize.body, fontWeight: '600', color: colors.text },
  lowQuantity: { color: colors.warning },
});