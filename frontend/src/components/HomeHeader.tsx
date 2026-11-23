import { useEffect, useRef } from 'react';
import { Bell, Settings, User } from 'lucide-react-native';
import {
  Animated,
  Image,
  Pressable,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { useResponsive } from '../hooks/useResponsive';
import { colors, fontSize, spacing } from '../theme';
import { Logo } from './Logo';

type Props = {
  /** Callback fired when the user taps the Profile icon. */
  onPressProfile?: () => void;
  /** Callback fired when the user taps the Settings icon. */
  onPressSettings?: () => void;
  /** Callback fired when the user taps the Alerts icon. */
  onPressAlerts?: () => void;
  /** When true, displays a pulsating unread indicator dot on the alerts icon. */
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
  avatarInitial,
}: Props) {
  const { isTablet, contentMaxWidth } = useResponsive();
  const pulseAnim = useRef(new Animated.Value(1)).current;

  // Run the pulse animation only while unread alerts exist and stop it on cleanup
  // to avoid leaking background animation timers when unmounted or cleared.
  useEffect(() => {
    if (!hasUnreadAlerts) {
      pulseAnim.setValue(1);
      return;
    }

    const loop = Animated.loop(
      Animated.sequence([
        Animated.timing(pulseAnim, {
          toValue: 1.35,
          duration: 700,
          useNativeDriver: true,
        }),
        Animated.timing(pulseAnim, {
          toValue: 1,
          duration: 700,
          useNativeDriver: true,
        }),
      ]),
    );
    loop.start();

    return () => {
      loop.stop();
    };
  }, [hasUnreadAlerts, pulseAnim]);

  const pulseOpacity = pulseAnim.interpolate({
    inputRange: [1, 1.35],
    outputRange: [1, 0.55],
  });

  return (
    <View style={styles.container}>
      {/* Align header actions to the dashboard content column on wide tablet displays */}
      <View
        testID="home-header-inner"
        style={[
          styles.inner,
          isTablet && styles.centered,
          isTablet && { maxWidth: contentMaxWidth },
        ]}
      >
        <Logo variant="header" />

        <View style={styles.actions}>
          <Pressable
            testID="home-profile-button"
            accessibilityRole="button"
            accessibilityLabel="User profile"
            onPress={onPressProfile}
            style={({ pressed }) => [
              styles.circleButton,
              styles.avatarButton,
              pressed && styles.pressed,
            ]}
          >
            {avatarUrl ? (
              <Image
                source={{ uri: avatarUrl }}
                style={styles.headerAvatarImage}
              />
            ) : avatarInitial ? (
              <Text style={styles.iconLetter}>{avatarInitial}</Text>
            ) : (
              <User size={18} color={colors.muted} />
            )}
          </Pressable>

          <Pressable
            testID="home-settings-button"
            accessibilityRole="button"
            accessibilityLabel="Settings"
            onPress={onPressSettings}
            style={({ pressed }) => [styles.circleButton, pressed && styles.pressed]}
          >
            <Settings size={18} color={colors.muted} />
          </Pressable>

          <Pressable
            testID="home-alerts-button"
            accessibilityRole="button"
            accessibilityLabel="Alerts"
            onPress={onPressAlerts}
            style={({ pressed }) => [styles.circleButton, pressed && styles.pressed]}
          >
            <Bell size={18} color={colors.muted} />
            {hasUnreadAlerts && (
              <Animated.View
                testID="home-alerts-unread-dot"
                style={[
                  styles.unreadDot,
                  {
                    opacity: pulseOpacity,
                    transform: [{ scale: pulseAnim }],
                  },
                ]}
              />
            )}
          </Pressable>
        </View>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    backgroundColor: colors.white,
    borderBottomWidth: 1,
    borderBottomColor: colors.borderLight,
    paddingHorizontal: spacing.xl,
    paddingTop: spacing.md,
    paddingBottom: spacing.lg,
  },
  inner: {
    width: '100%',
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  centered: {
    alignSelf: 'center',
  },
  actions: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.sm,
  },
  // Omit overflow: 'hidden' here so the pulsating unread dot on the bell button is not clipped.
  circleButton: {
    width: 36,
    height: 36,
    borderRadius: 18,
    borderWidth: 1,
    borderColor: colors.borderLight,
    backgroundColor: colors.inputBackground,
    alignItems: 'center',
    justifyContent: 'center',
    position: 'relative',
  },
  avatarButton: {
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
    fontSize: fontSize.body,
    fontWeight: '600',
    color: colors.muted,
  },
  unreadDot: {
    position: 'absolute',
    top: -1,
    right: -1,
    width: 10,
    height: 10,
    borderRadius: 5,
    backgroundColor: colors.primary,
    borderWidth: 1.5,
    borderColor: colors.white,
  },
});
