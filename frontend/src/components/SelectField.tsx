import { useState } from 'react';
import {
  Modal,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { cardRadius, colors, fontSize, radius, shadows, spacing } from '../theme';
import { useResponsive } from '../hooks/useResponsive';
import { Button } from './Button';
import { ListOption } from './ListOption';

type Props = {
  label: string;
  value: string;
  options: { label: string; value: string }[];
  onChange: (value: string) => void;
};

export function SelectField({ label, value, options, onChange }: Props) {
  const [open, setOpen] = useState(false);
  const { isTablet, modalMaxWidth } = useResponsive();
  return (
    <View style={styles.container}>
      <Text style={styles.label}>{label}</Text>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={label}
        accessibilityValue={{
          text: options.find(option => option.value === value)?.label,
        }}
        onPress={() => setOpen(true)}
        style={styles.field}
      >
        <Text style={styles.value}>
          {options.find(option => option.value === value)?.label}
        </Text>
        <Text style={styles.label}>⌄</Text>
      </Pressable>
      <Modal
        visible={open}
        transparent
        animationType="fade"
        onRequestClose={() => setOpen(false)}
      >
        <View style={styles.overlay}>
          <View
            style={[
              styles.dialog,
              isTablet && styles.dialogTablet,
              isTablet && { maxWidth: modalMaxWidth },
            ]}
            accessibilityViewIsModal
          >
            <Text style={styles.heading}>{label}</Text>
            <ScrollView>
              {options.map(option => (
                <ListOption
                  key={option.value}
                  title={option.label}
                  onPress={() => {
                    onChange(option.value);
                    setOpen(false);
                  }}
                />
              ))}
            </ScrollView>
            <Button
              title="Cancel"
              variant="outline"
              onPress={() => setOpen(false)}
            />
          </View>
        </View>
      </Modal>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { marginBottom: spacing.md },
  label: { fontSize: fontSize.small, color: colors.muted },
  field: {
    minHeight: 46,
    marginTop: spacing.sm,
    paddingHorizontal: spacing.md,
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: radius,
    backgroundColor: colors.inputBackground,
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.sm,
  },
  value: { flex: 1, fontSize: fontSize.body, color: colors.text },
  overlay: {
    flex: 1,
    justifyContent: 'center',
    padding: spacing.xl,
    backgroundColor: 'rgba(0,0,0,0.4)',
  },
  dialog: {
    width: '100%',
    maxHeight: '80%',
    padding: spacing.lg,
    borderRadius: cardRadius,
    backgroundColor: colors.white,
    ...shadows.elevated,
  },
  dialogTablet: {
    alignSelf: 'center',
  },
  heading: {
    fontSize: fontSize.title,
    color: colors.text,
    fontWeight: '600',
    marginBottom: spacing.lg,
  },
});
