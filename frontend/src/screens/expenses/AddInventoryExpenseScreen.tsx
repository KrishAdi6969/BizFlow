import { expenseService, apiDate } from '../../services/expenseService';
import { useApiResource } from '../../hooks/useApiResource';
import { ApiLoadState } from '../../components/ApiLoadState';
import { useCallback, useRef, useState } from 'react';
import { StyleSheet, Text } from 'react-native';
import {
  Banner,
  Button,
  Screen,
  SelectField,
  TextField,
} from '../../components';
import { useExpenses } from '../../context/ExpensesContext';
import { useForm } from '../../hooks/useForm';
import { useAppNavigation } from '../../navigation/routes';
import { colors, fontSize, spacing } from '../../theme';
import {
  validatePurchaseDate,
  validateUnitCost,
} from '../../utils/expenseValidation';

export function AddInventoryExpenseScreen() {
  const navigation = useAppNavigation();
  const { setMonth } = useExpenses();
  const load = useCallback(
    (signal: AbortSignal) => expenseService.inventoryOptions(signal),
    [],
  );
  const resource = useApiResource(load);
  const [itemId, setItemId] = useState('');
  const items = resource.data ?? [];
  const item =
    items.find(candidate => String(candidate.id) === itemId) ?? items[0];
  const saving = useRef(false);
  const { field, handleSubmit, submitting, submitError } = useForm(
    { cost: '', purchaseDate: '' },
    values => ({
      cost: validateUnitCost(values.cost),
      purchaseDate: validatePurchaseDate(values.purchaseDate),
    }),
  );
  const cost = field('cost').value;
  const total =
    !item || validateUnitCost(cost)
      ? undefined
      : (item.quantity * Math.round(Number(cost) * 100)) / 100;

  return (
    <Screen title="Add expense" variant="form">
      <ApiLoadState
        {...resource}
        empty={!items.length}
        emptyMessage="No inventory items available. Add inventory before recording an expense."
      />
      {!resource.loading && !resource.error && item && (
        <>
          <SelectField
            label="Item"
            value={String(item.id)}
            options={items.map(entry => ({
              value: String(entry.id),
              label: entry.name,
            }))}
            onChange={setItemId}
          />
          <TextField
            label="Quantity"
            value={`${item.quantity} (from inventory)`}
            editable={false}
          />
          <TextField
            label="Cost per unit"
            keyboardType="decimal-pad"
            placeholder="0.00"
            {...field('cost')}
          />
          <TextField
            label="Purchase date"
            placeholder="DD/MM/YYYY"
            keyboardType="numbers-and-punctuation"
            maxLength={10}
            {...field('purchaseDate')}
          />
          <Text style={styles.hint}>
            Total = quantity x cost per unit
            {total === undefined ? '' : `: ${total.toFixed(2)}`}
          </Text>
          <Button
            title="Save"
            loading={submitting}
            onPress={handleSubmit(async values => {
              if (saving.current) {
                return;
              }
              saving.current = true;
              try {
                const saved = await expenseService.createInventory({
                  inventoryItemId: item.id,
                  unitCost: Number(values.cost),
                  purchaseDate: apiDate(values.purchaseDate),
                });
                setMonth(saved.month);
                navigation.goBack();
              } finally {
                saving.current = false;
              }
            })}
          />
          {submitError && <Banner variant="error" message={submitError} />}
        </>
      )}
    </Screen>
  );
}
const styles = StyleSheet.create({
  hint: {
    fontSize: fontSize.small,
    color: colors.muted,
    marginBottom: spacing.md,
  },
});
