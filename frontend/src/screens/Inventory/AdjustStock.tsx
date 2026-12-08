import type { RouteProp } from '@react-navigation/native';
import { StyleSheet, Text } from 'react-native';
import { useRoute } from '@react-navigation/native';
import { useAppNavigation } from '../../navigation/routes';
import type { RootStackParamList } from '../../navigation/routes';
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
import { itemCount, packLabel } from '../../utils/inventoryFormat';
import { validateItemCount } from '../../utils/stockValidation';

const REASONS: { label: string; value: AdjustmentReason }[] = [
  { label: 'Count correction', value: 'COUNT_CORRECTION' },
  { label: 'Damaged', value: 'DAMAGED' },
  { label: 'Expired', value: 'EXPIRED' },
  { label: 'Lost', value: 'LOST' },
  { label: 'Found', value: 'FOUND' },
  { label: 'Other', value: 'OTHER' },
];

export function AdjustStock() {
  const navigation = useAppNavigation();
  const route = useRoute<RouteProp<RootStackParamList, 'AdjustStock'>>();
  const {
    itemId,
    itemName,
    sku,
    unit,
    current,
  } = route.params;
  const { token, businessId, signOut } = useAuth();

  const { field, handleSubmit, submitError, submitting } = useForm(
    { counted: '', reason: '', note: '' },
    values => ({
      counted:
        validateItemCount(values.counted) ??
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
    validateItemCount(counted.value) === undefined ? Number(counted.value) - current : null;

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
    <Screen title="Adjust stock" variant="form">
      {submitError ? <Banner message={submitError} variant="error" /> : null}
      {reason.error ? <Banner message={reason.error} variant="error" /> : null}

      <DetailRow label="Item" value={packLabel(itemName, sku, unit)} />
      <DetailRow label="Current quantity" value={itemCount(current)} />

      <TextField
        label="Counted quantity (items)"
        keyboardType="number-pad"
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
          {itemCount(change)}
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
