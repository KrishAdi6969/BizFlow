// src/components/SearchField.tsx
import { StyleSheet, TextInput, TextInputProps } from 'react-native';
import { colors, fontSize, radius, spacing } from '../theme';

/**
 * Label-less search input for list screens (Inventory, Expenses, Audits).
 *
 * Example usage:
 * ```tsx
 * <SearchField value={query} onChangeText={setQuery} placeholder="Search items..." />
 * ```
 */
export function SearchField(props: TextInputProps) {
  return (
    <TextInput
      accessibilityRole="search"
      accessibilityLabel="Search"
      placeholderTextColor={colors.muted}
      autoCapitalize="none"
      returnKeyType="search"
      style={styles.input}
      {...props}
    />
  );
}

const styles = StyleSheet.create({
  input: {
    height: 42,
    paddingHorizontal: spacing.md,
    borderRadius: radius,
    borderWidth: 1,
    borderColor: colors.border,
    backgroundColor: colors.inputBackground,
    fontSize: fontSize.body,
    color: colors.text,
    marginBottom: spacing.md,
  },
});