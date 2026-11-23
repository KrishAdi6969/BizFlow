import type { RouteProp } from '@react-navigation/native';
import { useRoute } from '@react-navigation/native';
import { useAppNavigation } from '../../navigation/routes';
import type { RootStackParamList } from '../../navigation/routes';
import { Banner } from '../../components/Banner';
import { Button } from '../../components/Button';
import { DetailRow } from '../../components/DetailRow';
import { Screen } from '../../components/Screen';
import { TextField } from '../../components/TextField';
import { useAuth } from '../../context/AuthContext';
import { useForm } from '../../hooks/useForm';
import { receiveStock, SessionExpiredError } from '../../services/inventoryService';
import {
  todayDisplayDate,
  toIsoDate,
  validateCostPerUnit,
  validateStockDate,
  validateStockQuantity,
} from '../../utils/stockValidation';
import { packLabel } from '../../utils/inventoryFormat';

export function ReceiveStock() {
  const navigation = useAppNavigation();
  const route = useRoute<RouteProp<RootStackParamList, 'ReceiveStock'>>();
  const {
    itemId,
    itemName,
    sku,
    unit,
  } = route.params;
  const { token, businessId, signOut } = useAuth();

  const { field, handleSubmit, submitError, submitting } = useForm(
    { quantity: '', supplier: '', date: todayDisplayDate(), unitCost: '' },
    values => ({
      quantity: validateStockQuantity(values.quantity),
      supplier: values.supplier.trim().length > 100 ? 'At most 100 characters.' : undefined,
      date: validateStockDate(values.date),
      unitCost: validateCostPerUnit(values.unitCost),
    }),
  );

  const confirm = handleSubmit(async values => {
    if (!token || !businessId) return;
    try {
      await receiveStock({ token, businessId: Number(businessId) }, itemId, {
        quantity: Number(values.quantity),
        supplier: values.supplier.trim() || undefined,
        transactionDate: toIsoDate(values.date),
        unitCost: Number(values.unitCost),
      });
      // Item details reloads on focus, so the new quantity shows straight away
      navigation.goBack();
    } catch (e) {
      if (e instanceof SessionExpiredError) signOut();
      throw e;
    }
  });

  return (
    <Screen title="Receive stock" variant="form">
      {submitError ? <Banner message={submitError} variant="error" /> : null}

      {/* The item is one pack size, e.g. "Rice - 1 kg"; receiving adds to how many of those packs there are */}
      <DetailRow label="Item" value={packLabel(itemName, sku, unit)} />

      <TextField
        label="Quantity received (items)"
        keyboardType="number-pad"
        {...field('quantity')}
      />

      <TextField
        label="Supplier"
        placeholder="Optional"
        autoCapitalize="words"
        maxLength={100}
        {...field('supplier')}
      />

      <TextField
        label="Date"
        hint="DD/MM/YYYY"
        keyboardType="numbers-and-punctuation"
        maxLength={10}
        {...field('date')}
      />

      <TextField
        label="Cost per unit"
        placeholder="0.00"
        keyboardType="decimal-pad"
        {...field('unitCost')}
      />

      <Button title="Confirm receipt" onPress={confirm} loading={submitting} />
    </Screen>
  );
}
