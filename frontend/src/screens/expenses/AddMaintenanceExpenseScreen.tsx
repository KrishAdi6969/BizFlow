import { expenseService } from '../../services/expenseService';
import { useApiResource } from '../../hooks/useApiResource';
import { ApiLoadState } from '../../components/ApiLoadState';
import {
  Banner,
  Button,
  Screen,
  SelectField,
  TextField,
} from '../../components';
import { useCallback, useRef, useState } from 'react';
import { StyleSheet, Text } from 'react-native';
import { useForm } from '../../hooks/useForm';
import { useAppNavigation } from '../../navigation/routes';
import { validateUnitCost } from '../../utils/expenseValidation';
import { validateRequired } from '../../utils/validation';
import { colors, fontSize, spacing } from '../../theme';

export function AddMaintenanceExpenseScreen() {
  const load = useCallback(
    (signal: AbortSignal) => expenseService.equipmentOptions(signal),
    [],
  );
  const resource = useApiResource(load);
  const [equipmentId, setEquipmentId] = useState('');
  const items = resource.data ?? [];
  const item =
    items.find(entry => String(entry.id) === equipmentId) ?? items[0];
  const saving = useRef(false);
  const navigation = useAppNavigation();
  const { field, handleSubmit, submitting, submitError } = useForm(
    { amount: '', description: '' },
    values => ({
      amount: validateUnitCost(values.amount),
      description:
        validateRequired(values.description, 'Description') ||
        (values.description.trim().length > 255
          ? 'Description must be at most 255 characters.'
          : undefined),
    }),
  );
  return (
    <Screen title="Maintenance expense" variant="form">
      <ApiLoadState
        {...resource}
        empty={!items.length}
        emptyMessage="No equipment available. Add equipment before recording maintenance."
      />
      {!resource.loading && !resource.error && item && (
        <>
          <SelectField
            label="Equipment"
            value={String(item.id)}
            options={items.map(option => ({
              value: String(option.id),
              label: option.name,
            }))}
            onChange={setEquipmentId}
          />
          {/* Filled from Analysis > Equipment reference; not editable here. */}
          <TextField
            label="Latest repair date"
            value={item.lastRepairDate ?? 'Not recorded'}
            editable={false}
            accessibilityState={{ disabled: true }}
          />
          {!item.lastRepairDate && (
            <Text style={styles.notice}>
              Record the latest repair date for {item.name} in Analysis &gt;
              Equipment reference before adding a maintenance expense.
            </Text>
          )}
          <TextField
            label="Amount"
            placeholder="0.00"
            keyboardType="decimal-pad"
            {...field('amount')}
          />
          <TextField label="Description" {...field('description')} />
          <Button
            title="Save"
            loading={submitting}
            disabled={!item.lastRepairDate}
            onPress={handleSubmit(async values => {
              if (saving.current || !item.lastRepairDate) {
                return;
              }
              saving.current = true;
              try {
                await expenseService.createMaintenance({
                  equipmentId: item.id,
                  amount: Number(values.amount),
                  description: values.description.trim(),
                });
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
  notice: {
    color: colors.muted,
    fontSize: fontSize.small,
    marginBottom: spacing.md,
  },
});
