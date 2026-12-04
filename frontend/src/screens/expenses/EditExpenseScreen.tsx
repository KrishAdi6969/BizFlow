import { RouteProp, useRoute } from '@react-navigation/native';
import { useRef } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { Banner, Button, Screen, TextField } from '../../components';
import { useExpenses } from '../../context/ExpensesContext';
import { useForm } from '../../hooks/useForm';
import { RootStackParamList, useAppNavigation } from '../../navigation/routes';
import { apiDate, expenseService } from '../../services/expenseService';
import { colors, fontSize, spacing } from '../../theme';
import {
  validatePurchaseDate,
  validateUnitCost,
} from '../../utils/expenseValidation';

export function EditExpenseScreen() {
  const navigation = useAppNavigation();
  const { setMonth } = useExpenses();
  const { params } = useRoute<RouteProp<RootStackParamList, 'EditExpense'>>();
  const inventory = params.category === 'Inventory';
  const maintenance = params.category === 'Maintenance';
  const saving = useRef(false);
  const { field, handleSubmit, submitting, submitError } = useForm(
    {
      amount: (inventory ? params.unitCost : params.amount).toFixed(2),
      date: params.date,
      description: maintenance ? params.description : '',
    },
    values => ({
      amount: validateUnitCost(values.amount),
      date: validatePurchaseDate(values.date),
      description:
        maintenance && !values.description.trim()
          ? 'Description is required.'
          : undefined,
    }),
  );
  const amount = field('amount').value;
  const total =
    inventory && !validateUnitCost(amount)
      ? (
          Math.round(params.quantity * Math.round(Number(amount) * 100)) / 100
        ).toFixed(2)
      : '—';

  const save = handleSubmit(async values => {
    if (saving.current) {
      return;
    }
    saving.current = true;
    const expenseDate = apiDate(values.date);
    try {
      if (inventory) {
        await expenseService.update(params.id, {
          category: params.category,
          expenseDate,
          unitCost: Number(values.amount),
        });
        setMonth(expenseDate.slice(0, 7));
      } else {
        const update = { expenseDate, amount: Number(values.amount) };
        await expenseService.update(
          params.id,
          maintenance
            ? {
                ...update,
                category: params.category,
                description: values.description.trim(),
              }
            : { ...update, category: params.category },
        );
      }
      if (navigation.isFocused()) {
        navigation.goBack();
      }
    } finally {
      saving.current = false;
    }
  });

  return (
    <Screen title="Edit expense" variant="form">
      <TextField
        label={inventory ? 'Item' : maintenance ? 'Equipment' : 'Category'}
        value={params.name}
        editable={false}
      />
      {inventory && (
        <TextField
          label="Quantity"
          value={String(params.quantity)}
          editable={false}
        />
      )}
      <TextField
        label={inventory ? 'Cost per unit' : 'Amount'}
        keyboardType="decimal-pad"
        editable={!submitting}
        {...field('amount')}
      />
      <TextField
        label={
          inventory ? 'Purchase date' : maintenance ? 'Repair date' : 'Date'
        }
        keyboardType="numbers-and-punctuation"
        placeholder="DD/MM/YYYY"
        maxLength={10}
        {...field('date')}
        // A maintenance repair date comes from the Analysis page and is not editable here.
        editable={!submitting && !maintenance}
      />
      {maintenance && (
        <TextField
          label="Description"
          maxLength={255}
          editable={!submitting}
          {...field('description')}
        />
      )}
      {inventory && <Text style={styles.total}>Total: {total}</Text>}
      {submitError && <Banner variant="error" message={submitError} />}
      <View style={styles.actions}>
        <View style={styles.action}>
          <Button
            title="Cancel"
            variant="outline"
            disabled={submitting}
            onPress={navigation.goBack}
          />
        </View>
        <View style={styles.action}>
          <Button title="Save changes" loading={submitting} onPress={save} />
        </View>
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  total: { color: colors.text, fontSize: fontSize.button, fontWeight: '600' },
  actions: { flexDirection: 'row', gap: spacing.md, marginTop: spacing.md },
  action: { flex: 1 },
});
