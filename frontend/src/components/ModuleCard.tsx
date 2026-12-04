import { ReactNode } from 'react';
import { Pressable, StyleProp, StyleSheet, Text, View, ViewStyle } from 'react-native';
import { cardRadius, colors, fontSize, shadows, spacing } from '../theme';

type Props = {
  /** The title of the module. */
  title: string;
  /** Optional icon displayed above the module title. */
  icon?: ReactNode;
  /** Visual color variant of the card. */
  variant?: 'default' | 'danger' | 'muted';
  /** Action executed when the card is pressed. */
  onPress: () => void;
  /** Whether the card is currently disabled. */
  disabled?: boolean;
  /** Optional container style overrides. */
  style?: StyleProp<ViewStyle>;
  /** Optional test identifier. */
  testID?: string;
};

/**
 * Interactive card component used in dashboard module grids.
 */
export function ModuleCard({
  title,
  icon,
  variant = 'default',
  onPress,
  disabled = false,
  style,
  testID,
}: Props) {
  return (
    <Pressable
      testID={testID}
      accessibilityRole="button"
      accessibilityLabel={title}
      accessibilityState={{ disabled }}
      onPress={onPress}
      disabled={disabled}
      style={({ pressed }) => [
        styles.card,
        variant === 'danger' && styles.cardDanger,
        variant === 'muted' && styles.cardMuted,
        style,
        pressed && styles.pressed,
        disabled && styles.disabled,
      ]}
    >
      {icon ? (
        <View
          style={[
            styles.iconBadge,
            variant === 'danger' && styles.iconBadgeDanger,
            variant === 'muted' && styles.iconBadgeMuted,
          ]}
        >
          {typeof icon === 'string' ? (
            <Text style={styles.icon}>{icon}</Text>
          ) : (
            icon
          )}
        </View>
      ) : null}
      <Text
        style={[
          styles.title,
          variant === 'danger' && styles.titleDanger,
          variant === 'muted' && styles.titleMuted,
        ]}
      >
        {title}
      </Text>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  card: {
    minHeight: 132,
    backgroundColor: colors.white,
    borderWidth: 1,
    borderColor: colors.borderLight,
    borderRadius: cardRadius,
    alignItems: 'center',
    justifyContent: 'center',
    paddingVertical: spacing.lg,
    paddingHorizontal: spacing.md,
    ...shadows.card,
  },
  cardDanger: {
    backgroundColor: colors.errorLight,
    borderColor: colors.error,
  },
  cardMuted: {
    backgroundColor: colors.inputBackground,
    borderColor: colors.border,
  },
  pressed: {
    opacity: 0.78,
  },
  disabled: {
    opacity: 0.6,
  },
  // Circular tinted badge gives each dashboard module icon consistent visual weight.
  iconBadge: {
    width: 52,
    height: 52,
    borderRadius: 26,
    backgroundColor: colors.primaryLight,
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: spacing.md,
  },
  iconBadgeDanger: {
    backgroundColor: colors.white,
  },
  iconBadgeMuted: {
    backgroundColor: colors.white,
  },
  icon: {
    fontSize: 24,
  },
  title: {
    fontSize: fontSize.button,
    fontWeight: '600',
    color: colors.text,
    textAlign: 'center',
  },
  titleDanger: {
    color: colors.error,
  },
  titleMuted: {
    color: colors.muted,
  },
});
