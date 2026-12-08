import type { RouteProp } from '@react-navigation/native';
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
  RemovalReason,
  removeStock,
  SessionExpiredError,
} from '../../services/inventoryService';
import { itemCount, packLabel } from '../../utils/inventoryFormat';
import { validateStockQuantity } from '../../utils/stockValidation';

const REASONS: { label: string; value: RemovalReason }[] = [
  { label: 'Used', value: 'USED' },
  { label: 'Wasted', value: 'WASTED' },
  { label: 'Sold', value: 'SOLD' },
];

export function RemoveStock() {
  const navigation = useAppNavigation();
  const route = useRoute<RouteProp<RootStackParamList, 'RemoveStock'>>();
  const {
    itemId,
    itemName,
    sku,
    unit,
    available,
  } = route.params;
  const { token, businessId, signOut } = useAuth();

  const { field, handleSubmit, submitError, submitting } = useForm(
    { quantity: '', reason: '', note: '' },
    values => ({
      quantity:
        validateStockQuantity(values.quantity) ??
        (Number(values.quantity) > available ? `Exceeds available (${available})` : undefined),
      reason: values.reason ? undefined : 'Please select a reason.',
      note: values.note.trim().length > 255 ? 'At most 255 characters.' : undefined,
    }),
  );
  const reason = field('reason');

  const confirm = handleSubmit(async values => {
    if (!token || !businessId) return;
    try {
      await removeStock({ token, businessId: Number(businessId) }, itemId, {
        quantity: Number(values.quantity),
        reason: values.reason as RemovalReason,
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
    <Screen title="Record removal" variant="form">
      {submitError ? <Banner message={submitError} variant="error" /> : null}
      {reason.error ? <Banner message={reason.error} variant="error" /> : null}

      <DetailRow label="Item" value={packLabel(itemName, sku, unit)} />
      <DetailRow label="Available" value={itemCount(available)} />

      <TextField
        label="Quantity removed (items)"
        keyboardType="number-pad"
        {...field('quantity')}
      />

      <SelectField
        label="Reason"
        value={reason.value}
        options={REASONS}
        onChange={reason.onChangeText}
      />

      <TextField label="Note" placeholder="Optional" maxLength={255} {...field('note')} />

      <Button title="Record removal" onPress={confirm} loading={submitting} />
    </Screen>
  );
}
