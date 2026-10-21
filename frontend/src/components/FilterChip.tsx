// src/components/FilterChip.tsx
import { Pressable, StyleSheet, Text } from 'react-native';
import { colors, fontSize, spacing } from '../theme';

type Props = {
  /** Chip label (e.g. "All", "Low stock"). */
  title: string;
  /** Selected chips are filled teal with white text. */
  selected?: boolean;
  onPress: () => void;
};

/**
 * Pill-shaped filter toggle used above lists.
 *
 * Example usage:
 * ```tsx
 * <FilterChip title="Low stock" selected={filter === 'low'} onPress={() => setFilter('low')} />
 * ```
 */
export function FilterChip({ title, selected, onPress }: Props) {
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityState={{ selected }}
      onPress={onPress}
      style={[styles.chip, selected && styles.selected]}
    >
      <Text style={[styles.text, selected && styles.selectedText]}>{title}</Text>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  chip: {
    height: 30,
    paddingHorizontal: spacing.md,
    borderRadius: 15,
    borderWidth: 1,
    borderColor: colors.border,
    backgroundColor: colors.inputBackground,
    alignItems: 'center',
    justifyContent: 'center',
  },
  selected: { backgroundColor: colors.primary, borderColor: colors.primary },
  text: { fontSize: fontSize.small, fontWeight: '500', color: colors.text },
  selectedText: { color: colors.white },
});