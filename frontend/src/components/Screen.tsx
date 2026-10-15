import { ReactNode } from 'react';
import {
  KeyboardAvoidingView,
  Platform,
  ScrollView,
  StyleSheet,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { colors, spacing } from '../theme';
import { ScreenHeader } from './ScreenHeader';

type Props = {
  /** Screen content elements (forms, cards, buttons, etc.). */
  children: ReactNode;
  /**
   * When provided, automatically renders a `ScreenHeader` with a back chevron
   * and this title at the top of the screen before the scrollable area.
   */
  title?: string;
};

/**
 * Standard layout wrapper for BizFlow screens.
 *
 * Provides out-of-the-box support for:
 * 1. Safe area insets (notches, dynamic islands, home bars) via `SafeAreaView`.
 * 2. Keyboard avoidance on iOS via `KeyboardAvoidingView` so inputs remain visible when focused.
 * 3. Scrolling with `keyboardShouldPersistTaps="handled"` so submit buttons can be tapped
 *    without first dismissing the virtual keyboard.
 * 4. Standard horizontal padding (24px) matching Figma designs.
 *
 * Example usage:
 * ```tsx
 * // Screen without back header (e.g., Login, Dashboard)
 * export function InventoryDashboard() {
 *   return (
 *     <Screen>
 *       <Text>Dashboard content...</Text>
 *     </Screen>
 *   );
 * }
 *
 * // Screen with back header (e.g., Add Item, Reset Password)
 * export function AddInventoryItemScreen() {
 *   return (
 *     <Screen title="Add Inventory Item">
 *       <TextField label="Item Name" ... />
 *     </Screen>
 *   );
 * }
 * ```
 */
export function Screen({ children, title }: Props) {
  return (
    <SafeAreaView style={styles.safeArea}>
      <KeyboardAvoidingView
        style={styles.flex}
        behavior={Platform.OS === 'ios' ? 'padding' : undefined}
      >
        {title && <ScreenHeader title={title} />}
        <ScrollView
          contentContainerStyle={styles.content}
          keyboardShouldPersistTaps="handled"
        >
          {children}
        </ScrollView>
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: colors.white },
  flex: { flex: 1 },
  content: { padding: spacing.xl, paddingTop: spacing.lg },
});
