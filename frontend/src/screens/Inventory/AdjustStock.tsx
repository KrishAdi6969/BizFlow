import { StyleSheet, Text } from 'react-native';
import { useNavigation, useRoute } from '@react-navigation/native';
import { Banner } from '../../components/Banner';
import { Button } from '../../components/Button';
import { DetailRow } from '../../components/DetailRow';
import { Screen } from '../../components/Screen';
import { SelectField } from '../../components/SelectField';
import { TextField } from '../../components/TextField';
import { useAuth } from '../../context/AuthContext';
import { useForm } from '../../hooks/useForm';
import {
  AdjustmentReason,
  adjustStock,
  SessionExpiredError,
} from '../../services/inventoryService';
import { colors, fontSize, spacing } from '../../theme';
import { validateCountedQuantity } from '../../utils/stockValidation';

const REASONS: { label: string; value: AdjustmentReason }[] = [
  { label: 'Count correction', value: 'COUNT_CORRECTION' },
  { label: 'Damaged', value: 'DAMAGED' },
  { label: 'Expired', value: 'EXPIRED' },
  { label: 'Lost', value: 'LOST' },
  { label: 'Found', value: 'FOUND' },
  { label: 'Other', value: 'OTHER' },
];

// Rounds away floating point noise (e.g. 0.1 + 0.2) to the 3 decimals the backend stores
const round3 = (n: number) => Math.round(n * 1000) / 1000;

export function AdjustStock() {
  const navigation = useNavigation<any>();
  const route = useRoute<any>();
  const {
    itemId,
    itemName,
    unit,
    current,
  }: { itemId: number; itemName: string; unit: string; current: number } = route.params;
  const { token, businessId, signOut } = useAuth();

  const { field, handleSubmit, submitError, submitting } = useForm(
    { counted: '', reason: '', note: '' },
    values => ({
      counted:
        validateCountedQuantity(values.counted) ??
        (Number(values.counted) === current
          ? 'Matches the current quantity; nothing to adjust.'
          : undefined),
      reason: values.reason ? undefined : 'Please select a reason.',
      note:
        values.reason === 'OTHER' && !values.note.trim()
          ? 'Please explain the adjustment.'
          : values.note.trim().length > 255
          ? 'At most 255 characters.'
          : undefined,
    }),
  );
  const counted = field('counted');
  const reason = field('reason');

  const change =
    validateCountedQuantity(counted.value) === undefined
      ? round3(Number(counted.value) - current)
      : null;

  const save = handleSubmit(async values => {
    if (!token || !businessId) return;
    try {
      await adjustStock({ token, businessId: Number(businessId) }, itemId, {
        countedQuantity: Number(values.counted),
        reason: values.reason as AdjustmentReason,
        note: values.note.trim() || undefined,
      });
      // Item details reloads on focus, so the new quantity shows straight away
      navigation.goBack();
    } catch (e) {
      if (e instanceof SessionExpiredError) signOut();
      throw e;
    }
  });

  return (
    <Screen title="Adjust stock">
      {submitError ? <Banner message={submitError} variant="error" /> : null}
      {reason.error ? <Banner message={reason.error} variant="error" /> : null}

      <DetailRow label="Item" value={itemName} />
      <DetailRow label="Current quantity" value={`${current} ${unit}`} />

      <TextField
        label={`Counted quantity (${unit})`}
        keyboardType="decimal-pad"
        {...counted}
      />

      <SelectField
        label="Reason"
        value={reason.value}
        options={REASONS}
        onChange={reason.onChangeText}
      />

      <TextField
        label="Note"
        placeholder={reason.value === 'OTHER' ? 'Required for Other' : 'Optional'}
        maxLength={255}
        {...field('note')}
      />

      {change !== null && change !== 0 ? (
        <Text style={styles.change}>
          Change: {change > 0 ? '+' : ''}
          {change} {unit}
        </Text>
      ) : null}

      <Button title="Save adjustment" onPress={save} loading={submitting} />
    </Screen>
  );
}

const styles = StyleSheet.create({
  change: {
    fontSize: fontSize.body,
    color: colors.text,
    fontWeight: '600',
    marginBottom: spacing.md,
  },
});
