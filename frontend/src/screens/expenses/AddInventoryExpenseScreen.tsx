import { useState } from 'react';
import { StyleSheet, Text } from 'react-native';
import { Button, Screen, SelectField, TextField } from '../../components';
import { inventoryItems, useExpenses } from '../../context/ExpensesContext';
import { useForm } from '../../hooks/useForm';
import { useAppNavigation } from '../../navigation/routes';
import { colors, fontSize, spacing } from '../../theme';
import {
  validatePurchaseDate,
  validateUnitCost,
} from '../../utils/expenseValidation';

export function AddInventoryExpenseScreen() {
  const navigation = useAppNavigation();
  const { addExpense, setMonth } = useExpenses();
  const [itemId, setItemId] = useState(inventoryItems[0].id);
  const item = inventoryItems.find(candidate => candidate.id === itemId)!;
  const { field, handleSubmit, submitting } = useForm(
    { cost: '', purchaseDate: '' },
    values => ({
      cost: validateUnitCost(values.cost),
      purchaseDate: validatePurchaseDate(values.purchaseDate),
    }),
  );
  const cost = field('cost').value;
  const total = validateUnitCost(cost)
    ? undefined
    : (item.quantity * Math.round(Number(cost) * 100)) / 100;

  return (
    <Screen title="Add expense">
      <SelectField
        label="Item"
        value={itemId}
        options={inventoryItems.map(entry => ({
          value: entry.id,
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
          const [, month, year] = values.purchaseDate.split('/');
          const expenseMonth = `${year}-${month}`;
          addExpense({
            category: 'Inventory',
            month: expenseMonth,
            purchaseDate: values.purchaseDate,
            description: `${item.name}   ${item.quantity} x ${Number(
              values.cost,
            ).toFixed(2)}`,
            amount:
              (item.quantity * Math.round(Number(values.cost) * 100)) / 100,
          });
          setMonth(expenseMonth);
          navigation.goBack();
        })}
      />
      <Text style={styles.notice}>
        Preview inventory data. Expenses are stored for this signed-in session
        only.
      </Text>
    </Screen>
  );
}
const styles = StyleSheet.create({
  hint: {
    fontSize: fontSize.small,
    color: colors.muted,
    marginBottom: spacing.md,
  },
  notice: {
    fontSize: fontSize.small,
    color: colors.muted,
    marginTop: spacing.md,
  },
});
