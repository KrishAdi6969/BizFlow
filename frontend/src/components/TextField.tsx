import { useState } from 'react';
import {
  Pressable,
  StyleSheet,
  Text,
  TextInput,
  TextInputProps,
  View,
} from 'react-native';
import { colors, fontSize, radius, spacing } from '../theme';

type Props = TextInputProps & {
  /** Label displayed above the input box (e.g., "Email", "SKU", "Item Name"). */
  label: string;
  /**
   * Validation error message.
   * When present, turns the input border and background red (#fef2f2 / #dc2626)
   * and displays the error message below the input box.
   */
  error?: string;
  /**
   * Informational text displayed below the input when there is no active error
   * (e.g., "Min. 8 characters", "DD/MM/YYYY", "Enter integer quantity").
   */
  hint?: string;
  /**
   * When true, masks the input text by default and provides an interactive
   * 'Show'/'Hide' toggle button to control visibility (fulfills Story #2 AC 4 and Story #5 AC 7).
   */
  secure?: boolean;
};

/**
 * Standard text input field for BizFlow forms.
 *
 * Designed to be reused across all input forms in the application:
 * - Auth (Email, Password, Name)
 * - Inventory (Item Name, SKU, Category, Quantity)
 * - Expenses (Cost per unit, Purchase Date, Description)
 * - Audits (Manual report details)
 *
 * Example usage:
 * ```tsx
 * // Simple text input
 * <TextField
 *   label="Item Name"
 *   placeholder="Office Supplies"
 *   value={name}
 *   onChangeText={setName}
 *   error={errors.name}
 * />
 *
 * // Numeric input with hint
 * <TextField
 *   label="Cost per Unit"
 *   placeholder="0.00"
 *   keyboardType="decimal-pad"
 *   hint="Amount in CAD"
 *   value={cost}
 *   onChangeText={setCost}
 * />
 *
 * // Secure password input
 * <TextField
 *   label="Password"
 *   placeholder="••••••••"
 *   secure
 *   value={password}
 *   onChangeText={setPassword}
 * />
 * ```
 */
export function TextField({ label, error, hint, secure, ...inputProps }: Props) {
  const [hidden, setHidden] = useState(true);
  const message = error ?? hint;

  return (
    <View style={styles.container}>
      <Text style={styles.label}>{label}</Text>
      <View style={[styles.inputBox, error ? styles.inputBoxError : null]}>
        <TextInput
          style={styles.input}
          placeholderTextColor={colors.muted}
          autoCapitalize="none"
          secureTextEntry={secure && hidden}
          accessibilityLabel={label}
          {...inputProps}
        />
        {secure && (
          <Pressable
            accessibilityRole="button"
            accessibilityLabel={hidden ? 'Show password' : 'Hide password'}
            onPress={() => setHidden(!hidden)}
            hitSlop={spacing.sm}
          >
            <Text style={styles.toggle}>{hidden ? 'Show' : 'Hide'}</Text>
          </Pressable>
        )}
      </View>
      {message && (
        <Text style={[styles.message, error ? styles.errorText : null]}>
          {message}
        </Text>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  container: { marginBottom: spacing.md },
  label: {
    fontSize: fontSize.small,
    fontWeight: '500',
    color: colors.muted,
    marginBottom: 6,
  },
  inputBox: {
    height: 46,
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: 14,
    borderRadius: radius,
    borderWidth: 1,
    borderColor: colors.border,
    backgroundColor: colors.inputBackground,
  },
  inputBoxError: {
    borderColor: colors.error,
    backgroundColor: colors.errorLight,
  },
  input: { flex: 1, fontSize: fontSize.body, color: colors.text },
  toggle: { fontSize: 11, color: colors.muted },
  message: {
    marginTop: 5,
    marginLeft: 2,
    fontSize: fontSize.small,
    color: colors.muted,
  },
  errorText: { color: colors.error },
});
