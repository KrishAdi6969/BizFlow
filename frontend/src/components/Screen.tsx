import { ReactNode } from 'react';
import {
  KeyboardAvoidingView,
  Platform,
  ScrollView,
  StyleSheet,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useResponsive } from '../hooks/useResponsive';
import { cardRadius, colors, shadows, spacing } from '../theme';
import { ScreenHeader } from './ScreenHeader';

type Props = {
  /** Screen content elements (forms, cards, buttons, etc.). */
  children: ReactNode;
  /**
   * When provided, automatically renders a `ScreenHeader` with a back chevron
   * and this title at the top of the screen before the scrollable area.
   */
  title?: string;
  /**
   * Controls tablet container width:
   * - `'default'`: centers content up to `contentMaxWidth` (840px) on tablets.
   * - `'form'`: centers content in an elevated card up to `formMaxWidth` (480px) on tablets.
   */
  variant?: 'default' | 'form';
  /**
   * When true (default), wraps children in a scrollable `ScrollView`.
   * Set to `false` on list screens that keep toolbars/actions pinned and manage
   * their own inner scrollable list container.
   */
  scroll?: boolean;
};

/**
 * Standard layout wrapper for BizFlow screens.
 *
 * Provides out-of-the-box support for:
 * 1. Safe area insets (notches, dynamic islands, home bars) via `SafeAreaView`.
 * 2. Keyboard avoidance on iOS via `KeyboardAvoidingView` so inputs remain visible when focused.
 * 3. Scrolling with `keyboardShouldPersistTaps="handled"` so submit buttons can be tapped
 *    without first dismissing the virtual keyboard.
 * 4. Standard horizontal padding (24px) on phones and centered max-width containers on tablets
 *    (`840px` for default screens, `480px` elevated card for `variant="form"`).
 *
 * Example usage:
 * ```tsx
 * // Screen without back header (e.g., Login, Dashboard)
 * export function LoginScreen() {
 *   return (
 *     <Screen variant="form">
 *       <Text>Form content...</Text>
 *     </Screen>
 *   );
 * }
 *
 * // Screen with back header (e.g., Add Item, Reset Password)
 * export function AddInventoryItemScreen() {
 *   return (
 *     <Screen title="Add Inventory Item" variant="form">
 *       <TextField label="Item Name" ... />
 *     </Screen>
 *   );
 * }
 * ```
 */
export function Screen({
  children,
  title,
  variant = 'default',
  scroll = true,
}: Props) {
  const { isTablet, contentMaxWidth, formMaxWidth } = useResponsive();
  const isForm = variant === 'form';

  const content = (
    <View
      testID="screen-content-container"
      style={[
        styles.inner,
        !scroll && styles.innerFixed,
        isTablet && styles.centered,
        isTablet && { maxWidth: isForm ? formMaxWidth : contentMaxWidth },
        isTablet && isForm && styles.tabletFormCard,
      ]}
    >
      {children}
    </View>
  );

  return (
    <SafeAreaView style={styles.safeArea}>
      <KeyboardAvoidingView
        style={styles.flex}
        behavior={Platform.OS === 'ios' ? 'padding' : undefined}
      >
        {title && <ScreenHeader title={title} />}
        {scroll ? (
          <ScrollView
            contentContainerStyle={[
              styles.scrollContent,
              isTablet && styles.tabletScrollContent,
              isTablet && isForm && !title && styles.tabletFormScrollCenter,
            ]}
            keyboardShouldPersistTaps="handled"
          >
            {content}
          </ScrollView>
        ) : (
          <View
            style={[
              styles.fixedContent,
              isTablet && styles.tabletScrollContent,
            ]}
          >
            {content}
          </View>
        )}
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: {
    flex: 1,
    backgroundColor: colors.background,
  },
  flex: {
    flex: 1,
  },
  scrollContent: {
    flexGrow: 1,
    padding: spacing.xl,
    paddingTop: spacing.lg,
  },
  fixedContent: {
    flex: 1,
    padding: spacing.xl,
    paddingTop: spacing.lg,
  },
  tabletScrollContent: {
    paddingHorizontal: spacing.xxl,
    paddingVertical: spacing.xl,
  },
  // Vertically balance standalone auth/form screens on tall tablet displays.
  tabletFormScrollCenter: {
    justifyContent: 'center',
  },
  inner: {
    width: '100%',
  },
  innerFixed: {
    flex: 1,
  },
  centered: {
    alignSelf: 'center',
  },
  tabletFormCard: {
    backgroundColor: colors.white,
    borderRadius: cardRadius,
    borderWidth: 1,
    borderColor: colors.borderLight,
    padding: spacing.xl,
    ...shadows.elevated,
  },
});
