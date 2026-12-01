import { useState } from 'react';
import { StyleSheet, Text, TextInput, View } from 'react-native';
import { Banner } from '../../components/Banner';
import { Screen } from '../../components/Screen';
import { useAppNavigation } from '../../navigation/routes';
import { ApiError } from '../../services/apiClient';
import { auditReportService } from '../../services/auditReportService';
import { useAuditReports } from './AuditReports';
import { auditReportFields, type AuditFieldName } from './auditFields';
import { AuditButton, auditStyles } from './auditStyles';
import { colors } from '../../theme';

type FieldName = AuditFieldName;
const fields = auditReportFields;

/** Backend field name -> form field name */
const serverFieldNames: Record<string, FieldName> = {
  title: 'title',
  auditDate: 'date',
  auditor: 'auditor',
  findings: 'findings',
  amount: 'amount',
};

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

function isFutureDate(value: string) {
  const [day, month, year] = value.split('/').map(Number);
  const today = new Date();
  const todayStart = new Date(
    today.getFullYear(),
    today.getMonth(),
    today.getDate(),
  );
  return new Date(year, month - 1, day) > todayStart;
}

function requiredText(value: string, label: string, max: number) {
  if (!value.trim()) {
    return `${label} is required.`;
  }
  return value.trim().length > max
    ? `${label} must be at most ${max} characters.`
    : '';
}

function validate(values: Record<FieldName, string>): Record<FieldName, string> {
  const date = values.date.trim();
  const amount = values.amount.trim();
  return {
    title: requiredText(values.title, 'Report title', 100),
    date: !date
      ? 'Audit date is required.'
      : !isValidDate(date)
        ? 'Enter a valid date as DD/MM/YYYY.'
        : isFutureDate(date)
          ? 'Audit date cannot be in the future.'
          : '',
    auditor: requiredText(values.auditor, 'Auditor', 100),
    findings:
      values.findings.trim().length > 2000
        ? 'Findings must be at most 2000 characters.'
        : '',
    amount:
      amount && !/^\d{1,13}(\.\d{1,2})?$/.test(amount)
        ? 'Enter a positive amount with at most two decimal places.'
        : '',
  };
}

export function AuditManualEntryScreen() {
  const navigation = useAppNavigation();
  const { addReport } = useAuditReports();
  const [values, setValues] = useState<Record<FieldName, string>>({
    title: '',
    date: '',
    auditor: '',
    findings: '',
    amount: '',
  });
  const [submitted, setSubmitted] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState<string>();
  const [serverErrors, setServerErrors] = useState<
    Partial<Record<FieldName, string>>
  >({});
  const errors = validate(values);

  async function save() {
    setSubmitted(true);
    // AC2: nothing is sent or saved until every required field is valid
    if (submitting || Object.values(errors).some(Boolean)) {
      return;
    }
    setSubmitting(true);
    setSubmitError(undefined);
    setServerErrors({});
    try {
      addReport(await auditReportService.createManual(values));
      navigation.goBack();
    } catch (error) {
      const fieldErrors: Partial<Record<FieldName, string>> = {};
      if (error instanceof ApiError) {
        for (const [name, message] of Object.entries(error.fieldErrors)) {
          if (serverFieldNames[name]) {
            fieldErrors[serverFieldNames[name]] = message;
          }
        }
      }
      setServerErrors(fieldErrors);
      setSubmitError(
        Object.keys(fieldErrors).length
          ? 'Fix the highlighted fields and try again.'
          : error instanceof Error
            ? error.message
            : 'The report could not be saved. Please try again.',
      );
      setSubmitting(false);
    }
  }

  return (
    <Screen title="Audit details">
      {!!submitError && <Banner variant="error" message={submitError} />}
      {fields.map(field => {
        const error =
          (submitted && errors[field.name]) || serverErrors[field.name];
        return (
          <View key={field.name} style={styles.field}>
            <Text style={auditStyles.label}>{field.label}</Text>
            <TextInput
              accessibilityLabel={field.label}
              placeholder={
                'placeholder' in field ? field.placeholder : undefined
              }
              placeholderTextColor={colors.muted}
              style={[styles.input, !!error && styles.invalid]}
              value={values[field.name]}
              keyboardType={
                field.name === 'amount' ? 'decimal-pad' : 'default'
              }
              onChangeText={value => {
                setValues(current => ({ ...current, [field.name]: value }));
                setServerErrors(current => ({
                  ...current,
                  [field.name]: undefined,
                }));
              }}
            />
            {!!error && (
              <Text accessibilityLiveRegion="polite" style={styles.error}>
                {error}
              </Text>
            )}
          </View>
        );
      })}
      <AuditButton
        title={submitting ? 'Saving...' : 'Save report'}
        disabled={submitting}
        onPress={save}
      />
    </Screen>
  );
}

const styles = StyleSheet.create({
  field: { gap: 5, marginBottom: 12 },
  input: {
    minHeight: 46,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: colors.border,
    backgroundColor: colors.inputBackground,
    color: colors.text,
    fontSize: 14,
    paddingHorizontal: 14,
  },
  invalid: { backgroundColor: colors.errorLight, borderColor: colors.error },
  error: { fontSize: 12, color: colors.error },
});
