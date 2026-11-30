import { ReactNode } from 'react';
import { ActivityIndicator, Pressable, StyleSheet, Text } from 'react-native';
import { colors, fontSize, radius, spacing } from '../theme';

type Props = {
  /** Label text displayed inside the button. */
  title: string;
  /** Callback fired when user taps the button. Disabled when `loading` is true. */
  onPress: () => void;
  /**
   * Visual style variant:
   * - `'primary'`: Solid teal background with white text (main CTA, e.g., Login, Save, Confirm)
   * - `'outline'`: White background with teal border (secondary action, e.g., Sign up with Google, Cancel)
   * @default 'primary'
   */
  variant?: 'primary' | 'outline';
  /** When true, replaces the button text with an ActivityIndicator and disables press events. */
  loading?: boolean;
  /** Optional icon rendered before the label (e.g. `<GoogleIcon />`). Hidden while loading. */
  icon?: ReactNode;
  /** When true, the button is dimmed and ignores presses (e.g. while another action runs). */
  disabled?: boolean;
};

/**
 * Standard reusable button for BizFlow action triggers.
 *
 * Designed to be reusable across all modules (Auth, Inventory, Expenses, Audit, Analytics).
 * Matches the 48px height, 8px corner radius, and font specifications from the Figma exports.
 *
 * Example usage:
 * ```tsx
 * <Button
 *   title="Save Inventory Item"
 *   onPress={handleSave}
 *   loading={isSubmitting}
 * />
 * <Button
 *   title="Cancel"
 *   variant="outline"
 *   onPress={navigation.goBack}
 * />
 * <Button
 *   title="Continue with Google"
 *   variant="outline"
 *   icon={<GoogleIcon />}
 *   onPress={signInWithGoogle}
 * />
 * ```
 */
export function Button({
  title,
  onPress,
  variant = 'primary',
  loading,
  icon,
  disabled,
}: Props) {
  const isPrimary = variant === 'primary';
  const textColor = isPrimary ? colors.white : colors.primary;
  const inactive = Boolean(loading || disabled);

  return (
    <Pressable
      accessibilityRole="button"
      accessibilityState={{ disabled: inactive, busy: loading }}
      onPress={onPress}
      disabled={inactive}
      style={({ pressed }) => [
        styles.base,
        isPrimary ? styles.primary : styles.outline,
        pressed && styles.pressed,
        disabled && !loading && styles.disabled,
      ]}
    >
      {loading ? (
        <ActivityIndicator color={textColor} />
      ) : (
        <>
          {icon}
          <Text style={[styles.text, { color: textColor }]}>{title}</Text>
        </>
      )}
    </Pressable>
  );
}

const styles = StyleSheet.create({
  base: {
    height: 48,
    borderRadius: radius,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: spacing.sm,
  },
  primary: { backgroundColor: colors.primary },
  outline: {
    backgroundColor: colors.white,
    borderWidth: 1,
    borderColor: colors.primary,
  },
  pressed: { opacity: 0.8 },
  disabled: { opacity: 0.5 },
  text: { fontSize: fontSize.button, fontWeight: '600' },
});
