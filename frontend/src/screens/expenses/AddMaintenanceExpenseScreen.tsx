import { Button, Screen, SelectField, TextField } from '../../components';
import { StyleSheet, Text } from 'react-native';
import { useState } from 'react';
import { equipmentItems, useExpenses } from '../../context/ExpensesContext';
import { useForm } from '../../hooks/useForm';
import { useAppNavigation } from '../../navigation/routes';
import { colors, fontSize, spacing } from '../../theme';
import {
  validatePurchaseDate,
  validateUnitCost,
} from '../../utils/expenseValidation';
import { validateRequired } from '../../utils/validation';

export function AddMaintenanceExpenseScreen() {
  const [equipmentId, setEquipmentId] = useState(equipmentItems[0].id);
  const { addExpense } = useExpenses();
  const navigation = useAppNavigation();
  const { field, handleSubmit, submitting } = useForm(
    { repairDate: '', amount: '', description: '' },
    values => ({
      repairDate: validatePurchaseDate(values.repairDate),
      amount: validateUnitCost(values.amount),
      description: validateRequired(values.description, 'Description'),
    }),
  );
  return (
    <Screen title="Maintenance expense">
      <SelectField
        label="Equipment"
        value={equipmentId}
        options={equipmentItems.map(item => ({
          value: item.id,
          label: item.name,
        }))}
        onChange={setEquipmentId}
      />
      <TextField
        label="Repair date"
        placeholder="DD/MM/YYYY"
        maxLength={10}
        keyboardType="numbers-and-punctuation"
        {...field('repairDate')}
      />
      <TextField
        label="Amount"
        placeholder="0.00"
        keyboardType="decimal-pad"
        {...field('amount')}
      />
      <TextField label="Description" {...field('description')} />
      <Text style={styles.hint}>
        Equipment list source needs client confirmation.
      </Text>
      <Button
        title="Save"
        loading={submitting}
        onPress={handleSubmit(async values => {
          const [, month, year] = values.repairDate.split('/');
          addExpense({
            category: 'Maintenance',
            month: `${year}-${month}`,
            equipmentId,
            repairDate: values.repairDate,
            description: values.description.trim(),
            amount: Math.round(Number(values.amount) * 100) / 100,
          });
          navigation.goBack();
        })}
      />
    </Screen>
  );
}
const styles = StyleSheet.create({
  hint: {
    color: colors.muted,
    fontSize: fontSize.small,
    marginBottom: spacing.md,
  },
});
