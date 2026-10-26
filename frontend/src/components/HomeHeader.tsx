import { Image, Pressable, StyleSheet, Text, View } from 'react-native';
import { colors, spacing } from '../theme';
import { Logo } from './Logo';

type Props = {
  /** Callback fired when the user taps the Profile icon. */
  onPressProfile?: () => void;
  /** Callback fired when the user taps the Settings icon ('G'). */
  onPressSettings?: () => void;
  /** Callback fired when the user taps the Alerts icon ('B'). */
  onPressAlerts?: () => void;
  /** When true, displays an unread indicator dot on the alerts icon. */
  hasUnreadAlerts?: boolean;
  /** Optional profile avatar image URL. */
  avatarUrl?: string;
  /** User name initial fallback displayed when no avatar image is available. */
  avatarInitial?: string;
};

/**
 * Top navigation header on the homepage displaying the logo and quick action
 * buttons for profile, settings, and alerts.
 */
export function HomeHeader({
  onPressProfile,
  onPressSettings,
  onPressAlerts,
  hasUnreadAlerts = false,
  avatarUrl,
  avatarInitial = 'U',
}: Props) {
  return (
    <View style={styles.container}>
      <Logo variant="header" />

      <View style={styles.actions}>
        <Pressable
          testID="home-profile-button"
          accessibilityRole="button"
          accessibilityLabel="User profile"
          onPress={onPressProfile}
          style={({ pressed }) => [styles.circleButton, pressed && styles.pressed]}
        >
          {avatarUrl ? (
            <Image
              source={{ uri: avatarUrl }}
              style={styles.headerAvatarImage}
            />
          ) : (
            <Text style={styles.iconLetter}>{avatarInitial}</Text>
          )}
        </Pressable>

        <Pressable
          testID="home-settings-button"
          accessibilityRole="button"
          accessibilityLabel="Settings"
          onPress={onPressSettings}
          style={({ pressed }) => [styles.circleButton, pressed && styles.pressed]}
        >
          <Text style={styles.iconLetter}>G</Text>
        </Pressable>

        <Pressable
          testID="home-alerts-button"
          accessibilityRole="button"
          accessibilityLabel="Alerts"
          onPress={onPressAlerts}
          style={({ pressed }) => [styles.circleButton, pressed && styles.pressed]}
        >
          <Text style={styles.iconLetter}>B</Text>
          {hasUnreadAlerts && <View style={styles.unreadDot} />}
        </Pressable>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: spacing.xl,
    paddingTop: spacing.md,
    paddingBottom: spacing.lg,
    backgroundColor: colors.white,
  },
  actions: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.sm,
  },
  circleButton: {
    width: 36,
    height: 36,
    borderRadius: 18,
    borderWidth: 1,
    borderColor: colors.border,
    backgroundColor: colors.inputBackground,
    alignItems: 'center',
    justifyContent: 'center',
    position: 'relative',
    overflow: 'hidden',
  },
  headerAvatarImage: {
    width: 34,
    height: 34,
    borderRadius: 17,
  },
  pressed: {
    opacity: 0.7,
  },
  iconLetter: {
    fontSize: 13,
    fontWeight: '600',
    color: colors.muted,
  },
  unreadDot: {
    position: 'absolute',
    top: 2,
    right: 2,
    width: 8,
    height: 8,
    borderRadius: 4,
    backgroundColor: colors.primary,
  },
});
