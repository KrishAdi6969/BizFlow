import {
  Pressable,
  StyleSheet,
  Text,
  type StyleProp,
  type ViewStyle,
} from 'react-native';

const teal = '#0f766e';

export const auditStyles = StyleSheet.create({
  heading: { fontSize: 14, fontWeight: '600', color: '#1f2937' },
  label: { fontSize: 12, color: '#64748b' },
  value: { fontSize: 16, fontWeight: '500', color: '#1f2937' },
});

type ButtonProps = {
  title: string;
  onPress: () => void;
  variant?: 'primary' | 'outline' | 'danger';
  large?: boolean;
  disabled?: boolean;
  style?: StyleProp<ViewStyle>;
};

export function AuditButton({
  title,
  onPress,
  variant = 'primary',
  large,
  disabled,
  style,
}: ButtonProps) {
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityState={{ disabled }}
      onPress={onPress}
      disabled={disabled}
      style={[
        styles.button,
        styles[variant],
        large && styles.large,
        disabled && styles.disabled,
        style,
      ]}
    >
      <Text
        style={[styles.buttonText, variant === 'outline' && styles.outlineText]}
      >
        {title}
      </Text>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  button: {
    minHeight: 48,
    borderRadius: 8,
    padding: 12,
    alignItems: 'center',
    justifyContent: 'center',
  },
  large: { minHeight: 60 },
  primary: { backgroundColor: teal },
  outline: { borderWidth: 1, borderColor: teal },
  danger: { backgroundColor: '#dc2626' },
  disabled: { opacity: 0.5 },
  buttonText: {
    fontSize: 15,
    fontWeight: '600',
    color: '#fff',
    textAlign: 'center',
  },
  outlineText: { color: teal },
});
