import {
  equipmentService,
  Equipment,
  CreateEquipment,
} from '../../services/equipmentService';
import { useApiResource } from '../../hooks/useApiResource';
import { ApiLoadState } from '../../components/ApiLoadState';
import { useCallback, useRef, useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { Banner, Button, Screen, TextField } from '../../components';
import { useForm } from '../../hooks/useForm';
import { useResponsive } from '../../hooks/useResponsive';
import { cardRadius, colors, fontSize, shadows, spacing } from '../../theme';
import { validateRequired } from '../../utils/validation';

export function EquipmentScreen() {
  const { isTablet } = useResponsive();
  const load = useCallback(
    (signal: AbortSignal) => equipmentService.list(signal),
    [],
  );
  const resource = useApiResource(load);
  const equipment = resource.data ?? [];
  const [formVersion, setFormVersion] = useState(0);

  return (
    <Screen title="Equipment">
      <ApiLoadState {...resource} />
      {/* On tablets, show the Add Equipment form beside the single-column list */}
      <View
        testID="equipment-content-layout"
        style={[styles.splitLayout, isTablet && styles.splitLayoutTablet]}
      >
        {!resource.loading && !resource.error && (
          <View style={[styles.formCard, isTablet && styles.formPaneTablet]}>
            <EquipmentForm
              key={formVersion}
              onSave={() => {
                resource.retry();
                setFormVersion(current => current + 1);
              }}
            />
          </View>
        )}

        <View style={isTablet ? styles.listPaneTablet : undefined}>
          {!resource.loading && !resource.error && equipment.length === 0 && (
            <Text style={styles.notice}>
              No equipment yet. Add your first item above.
            </Text>
          )}
          {equipment.length > 0 && (
            <Text style={[styles.heading, isTablet && styles.headingTablet]}>
              Equipment
            </Text>
          )}
          <View style={styles.list}>
            {equipment.map(entry => (
              <View
                key={entry.id}
                testID="equipment-list-item"
                style={styles.card}
              >
                <View style={styles.details}>
                  <Text style={styles.name}>{entry.name}</Text>
                  <Text style={styles.company}>{entry.company}</Text>
                </View>
                <Text style={styles.cost}>{entry.cost.toFixed(2)}</Text>
              </View>
            ))}
          </View>
        </View>
      </View>
    </Screen>
  );
}

function EquipmentForm({ onSave }: { onSave: (entry: Equipment) => void }) {
  const saving = useRef(false);
  const { field, handleSubmit, submitting, submitError } = useForm(
    { name: '', company: '', cost: '' },
    values => ({
      name:
        validateRequired(values.name, 'Name') ||
        (values.name.trim().length > 50
          ? 'Name must be at most 50 characters.'
          : undefined),
      company:
        validateRequired(values.company, 'Company') ||
        (values.company.trim().length > 255
          ? 'Company must be at most 255 characters.'
          : undefined),
      cost:
        /^\d+(\.\d{1,2})?$/.test(values.cost) &&
        Number(values.cost) > 0 &&
        Number(values.cost) <= 9999999999999.99
          ? undefined
          : 'Enter a cost greater than 0 with up to two decimal places.',
    }),
  );
  return (
    <View>
      <TextField
        label="Name"
        placeholder="Equipment name"
        autoCapitalize="words"
        {...field('name')}
      />
      <TextField
        label="Company"
        placeholder="Company name"
        autoCapitalize="words"
        {...field('company')}
      />
      <TextField
        label="Cost"
        placeholder="0.00"
        keyboardType="decimal-pad"
        {...field('cost')}
      />
      {submitError && <Banner variant="error" message={submitError} />}
      <Button
        title="Save equipment"
        loading={submitting}
        onPress={handleSubmit(async values => {
          if (saving.current) {
            return;
          }
          saving.current = true;
          const entry: CreateEquipment = {
            name: values.name.trim(),
            company: values.company.trim(),
            cost: Math.round(Number(values.cost) * 100) / 100,
          };
          try {
            onSave(await equipmentService.create(entry));
          } finally {
            saving.current = false;
          }
        })}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  splitLayout: { gap: spacing.lg },
  splitLayoutTablet: { flexDirection: 'row', alignItems: 'flex-start' },
  formPaneTablet: { width: 340 },
  listPaneTablet: { flex: 1 },
  formCard: {
    width: '100%',
    backgroundColor: colors.white,
    borderWidth: 1,
    borderColor: colors.borderLight,
    borderRadius: cardRadius,
    padding: spacing.lg,
    ...shadows.card,
  },
  notice: {
    color: colors.muted,
    fontSize: fontSize.small,
    marginVertical: spacing.md,
  },
  heading: {
    color: colors.text,
    fontSize: fontSize.title,
    fontWeight: '600',
    marginBottom: spacing.md,
  },
  headingTablet: { marginTop: 0 },
  list: { gap: spacing.sm },
  card: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.md,
    padding: spacing.lg,
    backgroundColor: colors.white,
    borderWidth: 1,
    borderColor: colors.borderLight,
    borderRadius: cardRadius,
    ...shadows.card,
  },
  details: { flex: 1, gap: spacing.xs },
  name: { color: colors.text, fontSize: fontSize.body, fontWeight: '600' },
  company: { color: colors.muted, fontSize: fontSize.body },
  cost: { color: colors.text, fontSize: fontSize.body, fontWeight: '600' },
});
