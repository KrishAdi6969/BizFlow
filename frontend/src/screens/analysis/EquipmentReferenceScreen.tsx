import { useCallback, useRef, useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import {
  Banner,
  Button,
  Screen,
  SelectField,
  TextField,
} from '../../components';
import { ApiLoadState } from '../../components/ApiLoadState';
import { useApiResource } from '../../hooks/useApiResource';
import { useForm } from '../../hooks/useForm';
import { equipmentService } from '../../services/equipmentService';
import { apiDate, displayDate } from '../../services/expenseService';
import { colors, fontSize, radius, spacing } from '../../theme';
import { validatePurchaseDate } from '../../utils/expenseValidation';

/** DD/MM/YYYY, a real date, and not after today. */
export function validateRepairDate(value: string): string | undefined {
  const invalid = validatePurchaseDate(value);
  if (invalid) {
    return invalid;
  }
  const [day, month, year] = value.split('/').map(Number);
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  return new Date(year, month - 1, day) > today
    ? 'Repair date cannot be in the future.'
    : undefined;
}

/**
 * Analysis > Equipment reference: records each equipment's latest
 * repair/maintenance date. The Expense page shows this date, read-only,
 * when a maintenance expense is added.
 */
export function EquipmentReferenceScreen() {
  const load = useCallback(
    (signal: AbortSignal) => equipmentService.list(signal),
    [],
  );
  const resource = useApiResource(load);
  const equipment = resource.data ?? [];
  const [equipmentId, setEquipmentId] = useState('');
  const selected =
    equipment.find(entry => String(entry.id) === equipmentId) ?? equipment[0];
  const [saved, setSaved] = useState<string>();
  const saving = useRef(false);
  const { field, handleSubmit, submitting, submitError } = useForm(
    { repairDate: '' },
    values => ({ repairDate: validateRepairDate(values.repairDate) }),
  );

  const save = handleSubmit(async values => {
    if (saving.current || !selected) {
      return;
    }
    saving.current = true;
    setSaved(undefined);
    try {
      await equipmentService.updateRepairDate(
        selected.id,
        apiDate(values.repairDate),
      );
      setSaved(
        `Latest repair date for ${selected.name} saved as ${values.repairDate}.`,
      );
      field('repairDate').onChangeText('');
      resource.retry();
    } finally {
      saving.current = false;
    }
  });

  return (
    <Screen title="Equipment reference">
      <ApiLoadState
        {...resource}
        empty={!equipment.length}
        emptyMessage="No equipment yet. Add equipment from the Home page first."
      />
      {!resource.loading && !resource.error && selected && (
        <>
          <SelectField
            label="Equipment"
            value={String(selected.id)}
            options={equipment.map(entry => ({
              value: String(entry.id),
              label: entry.name,
            }))}
            onChange={value => {
              setEquipmentId(value);
              setSaved(undefined);
            }}
          />
          <TextField
            label="Latest repair date"
            placeholder="DD/MM/YYYY"
            maxLength={10}
            keyboardType="numbers-and-punctuation"
            editable={!submitting}
            {...field('repairDate')}
          />
          {submitError && <Banner variant="error" message={submitError} />}
          {saved && <Banner variant="success" message={saved} />}
          <Button title="Save repair date" loading={submitting} onPress={save} />
        </>
      )}
      {equipment.length > 0 && (
        <Text style={styles.heading}>Latest repair dates</Text>
      )}
      {equipment.map(entry => (
        <View key={entry.id} style={styles.card}>
          <View style={styles.details}>
            <Text style={styles.name}>{entry.name}</Text>
            <Text style={styles.muted}>{entry.company}</Text>
          </View>
          <Text style={entry.lastRepairDate ? styles.date : styles.muted}>
            {entry.lastRepairDate
              ? displayDate(entry.lastRepairDate)
              : 'Not recorded'}
          </Text>
        </View>
      ))}
    </Screen>
  );
}

const styles = StyleSheet.create({
  heading: {
    color: colors.text,
    fontSize: fontSize.title,
    fontWeight: '600',
    marginVertical: spacing.md,
  },
  card: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.md,
    padding: spacing.lg,
    backgroundColor: colors.inputBackground,
    borderRadius: radius,
    marginBottom: spacing.sm,
  },
  details: { flex: 1, gap: spacing.xs },
  name: { color: colors.text, fontSize: fontSize.body, fontWeight: '600' },
  muted: { color: colors.muted, fontSize: fontSize.body },
  date: { color: colors.text, fontSize: fontSize.body, fontWeight: '500' },
});
