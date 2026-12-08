import { ReactNode } from 'react';
import { Modal, StyleProp, StyleSheet, Text, View, ViewStyle } from 'react-native';
import { useResponsive } from '../hooks/useResponsive';
import { cardRadius, colors, fontSize, radius, shadows, spacing } from '../theme';
import { Button } from './Button';

type Props = {
  /** Controls visibility of the picker dialog. */
  visible: boolean;
  /** Dialog heading displayed above the picker contents. */
  title: string;
  /** Callback fired when the user dismisses or taps Cancel. */
  onClose: () => void;
  /** Optional testID applied to the dialog card container. */
  dialogTestID?: string;
  /** Optional style override for the dialog card (e.g., fixed height for FlatList). */
  dialogStyle?: StyleProp<ViewStyle>;
  /** Body content rendered between the heading and Cancel button. */
  children: ReactNode;
};

/**
 * Shared centered modal dialog used by dropdown/search pickers so backdrop
 * styling, tablet max-width constraints, and elevation stay consistent.
 */
export function PickerModal({
  visible,
  title,
  onClose,
  dialogTestID,
  dialogStyle,
  children,
}: Props) {
  const { isTablet, modalMaxWidth } = useResponsive();

  return (
    <Modal visible={visible} transparent animationType="fade" onRequestClose={onClose}>
      <View style={pickerStyles.overlay}>
        <View
          testID={dialogTestID}
          style={[
            pickerStyles.dialog,
            dialogStyle,
            isTablet && pickerStyles.dialogTablet,
            isTablet && { maxWidth: modalMaxWidth },
          ]}
          accessibilityViewIsModal
        >
          <Text style={pickerStyles.heading}>{title}</Text>
          {children}
          <Button title="Cancel" variant="outline" onPress={onClose} />
        </View>
      </View>
    </Modal>
  );
}

/** Shared trigger-field and modal styles reused across SelectField, SearchSelectField, and picker dialogs. */
export const pickerStyles = StyleSheet.create({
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
    backgroundColor: colors.overlay,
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
