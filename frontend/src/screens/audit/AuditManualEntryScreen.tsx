import { useState } from 'react';
import { StyleSheet, Text, TextInput, View } from 'react-native';
import { Screen } from '../../components/Screen';
import { useAppNavigation } from '../../navigation/routes';
import { useAuditReports } from './AuditReports';
import { AuditButton, auditStyles } from './auditStyles';

const fields = [
  { name: 'title', label: 'Report title' },
  { name: 'date', label: 'Audit date', placeholder: 'DD/MM/YYYY' },
  { name: 'auditor', label: 'Auditor' },
  { name: 'findings', label: 'Findings (provisional)' },
  { name: 'amount', label: 'Amount (provisional)' },
] as const;

function isValidDate(value: string) {
  const match = /^(\d{2})\/(\d{2})\/(\d{4})$/.exec(value);
  if (!match) {
    return false;
  }
  const [, day, month, year] = match;
  const date = new Date(`${year}-${month}-${day}T00:00:00Z`);
  return (
    date.getUTCDate() === Number(day) &&
    date.getUTCMonth() + 1 === Number(month)
  );
}

export function AuditManualEntryScreen() {
  const navigation = useAppNavigation();
  const { addReport } = useAuditReports();
  const [values, setValues] = useState({
    title: '',
    date: '',
    auditor: '',
    findings: '',
    amount: '',
  });
  const [submitted, setSubmitted] = useState(false);
  const errors = {
    title: values.title.trim() ? '' : 'Required',
    date: isValidDate(values.date.trim())
      ? ''
      : 'Enter a valid date as DD/MM/YYYY',
    auditor: values.auditor.trim() ? '' : 'Required',
    findings: '',
    amount: '',
  };

  function save() {
    setSubmitted(true);
    if (Object.values(errors).some(Boolean)) {
      return;
    }
    addReport({
      id: String(Date.now()),
      source: 'manual',
      title: values.title.trim(),
      date: values.date.trim(),
      auditor: values.auditor.trim(),
      findings: values.findings.trim(),
      amount: values.amount.trim(),
    });
    navigation.goBack();
  }

  return (
    <Screen title="Audit details">
      {fields.map(field => {
        const error = submitted && errors[field.name];
        return (
          <View key={field.name} style={styles.field}>
            <Text style={auditStyles.label}>{field.label}</Text>
            <TextInput
              accessibilityLabel={field.label}
              placeholder={
                'placeholder' in field ? field.placeholder : undefined
              }
              placeholderTextColor="#64748b"
              style={[styles.input, !!error && styles.invalid]}
              value={values[field.name]}
              onChangeText={value =>
                setValues(current => ({ ...current, [field.name]: value }))
              }
            />
            {!!error && (
              <Text accessibilityLiveRegion="polite" style={styles.error}>
                {error}
              </Text>
            )}
          </View>
        );
      })}
      <AuditButton title="Save report" onPress={save} />
    </Screen>
  );
}

const styles = StyleSheet.create({
  field: { gap: 5, marginBottom: 12 },
  input: {
    minHeight: 46,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: '#cbd5e1',
    backgroundColor: '#f1f5f9',
    color: '#1f2937',
    fontSize: 14,
    paddingHorizontal: 14,
  },
  invalid: { backgroundColor: '#fef2f2', borderColor: '#dc2626' },
  error: { fontSize: 12, color: '#dc2626' },
});
