import { expenseService, apiDate } from '../../services/expenseService';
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
import { useForm } from '../../hooks/useForm';
import { useAppNavigation } from '../../navigation/routes';
import {
  validatePurchaseDate,
  validateUnitCost,
} from '../../utils/expenseValidation';
import { validateRequired } from '../../utils/validation';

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
    { repairDate: '', amount: '', description: '' },
    values => ({
      repairDate: validatePurchaseDate(values.repairDate),
      amount: validateUnitCost(values.amount),
      description:
        validateRequired(values.description, 'Description') ||
        (values.description.trim().length > 255
          ? 'Description must be at most 255 characters.'
          : undefined),
    }),
  );
  return (
    <Screen title="Maintenance expense">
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
          <Button
            title="Save"
            loading={submitting}
            onPress={handleSubmit(async values => {
              if (saving.current) {
                return;
              }
              saving.current = true;
              try {
                await expenseService.createMaintenance({
                  equipmentId: item.id,
                  repairDate: apiDate(values.repairDate),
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
