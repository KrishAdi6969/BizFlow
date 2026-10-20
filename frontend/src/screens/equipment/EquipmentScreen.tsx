import { useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { Button, Screen, TextField } from '../../components';
import { useForm } from '../../hooks/useForm';
import { colors, fontSize, radius, spacing } from '../../theme';
import { validateRequired } from '../../utils/validation';

type Equipment = { name: string; company: string; cost: number };

export function EquipmentScreen() {
  const [equipment, setEquipment] = useState<Equipment[]>([]);
  const [formVersion, setFormVersion] = useState(0);

  return (
    <Screen title="Equipment">
      <EquipmentForm
        key={formVersion}
        onSave={entry => {
          setEquipment(current => [...current, entry]);
          setFormVersion(current => current + 1);
        }}
      />
      <Text style={styles.notice}>
        Equipment is kept only while this screen is open.
      </Text>
      {equipment.length > 0 && (
        <Text style={styles.heading}>Added equipment</Text>
      )}
      {equipment.map((entry, index) => (
        <View key={index} style={styles.card}>
          <View style={styles.details}>
            <Text style={styles.name}>{entry.name}</Text>
            <Text style={styles.company}>{entry.company}</Text>
          </View>
          <Text style={styles.cost}>{entry.cost.toFixed(2)}</Text>
        </View>
      ))}
    </Screen>
  );
}

function EquipmentForm({ onSave }: { onSave: (entry: Equipment) => void }) {
  const { field, handleSubmit, submitting } = useForm(
    { name: '', company: '', cost: '' },
    values => ({
      name: validateRequired(values.name, 'Name'),
      company: validateRequired(values.company, 'Company'),
      cost:
        /^\d+(\.\d{1,2})?$/.test(values.cost) &&
        Number(values.cost) > 0 &&
        Number(values.cost) <= Number.MAX_SAFE_INTEGER / 100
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
      <Button
        title="Save equipment"
        loading={submitting}
        onPress={handleSubmit(async values => {
          onSave({
            name: values.name.trim(),
            company: values.company.trim(),
            cost: Math.round(Number(values.cost) * 100) / 100,
          });
        })}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  notice: {
    color: colors.muted,
    fontSize: fontSize.small,
    marginVertical: spacing.md,
  },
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
  company: { color: colors.muted, fontSize: fontSize.body },
  cost: { color: colors.text, fontSize: fontSize.body, fontWeight: '500' },
});
