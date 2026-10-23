// src/components/InventoryRow.tsx
import { Pressable, StyleSheet, Text } from 'react-native';
import { colors, fontSize, radius, spacing } from '../theme';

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
    minHeight: 48,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: spacing.md,
    borderRadius: radius,
    backgroundColor: colors.inputBackground,
    marginBottom: spacing.sm,
  },
  low: { backgroundColor: colors.warningLight },
  pressed: { opacity: 0.7 },
  name: { fontSize: fontSize.body, fontWeight: '500', color: colors.text },
  quantity: { fontSize: fontSize.body, fontWeight: '600', color: colors.text },
  lowQuantity: { color: colors.warning },
});