import { ReactNode } from 'react';
import { Pressable, StyleProp, StyleSheet, Text, View, ViewStyle } from 'react-native';
import { colors } from '../theme';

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
        typeof icon === 'string' ? (
          <Text style={styles.icon}>{icon}</Text>
        ) : (
          <View style={styles.iconContainer}>{icon}</View>
        )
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
    height: 120,
    backgroundColor: colors.primaryLight,
    borderWidth: 1,
    borderColor: colors.primary,
    borderRadius: 12,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 12,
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
    opacity: 0.75,
  },
  disabled: {
    opacity: 0.6,
  },
  iconContainer: {
    marginBottom: 8,
    alignItems: 'center',
    justifyContent: 'center',
  },
  icon: {
    fontSize: 28,
    marginBottom: 6,
  },
  title: {
    fontSize: 16,
    fontWeight: '600',
    color: colors.primary,
    textAlign: 'center',
  },
  titleDanger: {
    color: colors.error,
  },
  titleMuted: {
    color: colors.muted,
  },
});
