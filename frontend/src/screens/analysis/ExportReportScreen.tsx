import { useState } from 'react';
import { StyleSheet, Text } from 'react-native';
import { Banner, Button, Screen, SelectField } from '../../components';
import { useSubmit } from '../../hooks/useSubmit';
import {
  exportFormats,
  exportReports,
  saveAnalysisReport,
} from '../../services/analysisExportService';
import { colors, fontSize, spacing } from '../../theme';

function recentPeriods() {
  const today = new Date();
  return Array.from({ length: 12 }, (_, offset) => {
    const date = new Date(today.getFullYear(), today.getMonth() - offset, 1);
    return {
      label: date.toLocaleDateString('en', { month: 'short', year: 'numeric' }),
      value: `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(
        2,
        '0',
      )}`,
    };
  });
}

export function ExportReportScreen() {
  const [periods] = useState(recentPeriods);
  const [report, setReport] = useState<string>(exportReports[0].value);
  const [period, setPeriod] = useState(periods[0].value);
  const [format, setFormat] = useState<string>(exportFormats[0].value);
  const [savedFile, setSavedFile] = useState<string>();
  const { error, submitting, run } = useSubmit();

  const save = () => {
    const reportOption = exportReports.find(option => option.value === report);
    const formatOption = exportFormats.find(option => option.value === format);
    if (reportOption && formatOption) {
      run(async () => {
        setSavedFile(undefined);
        setSavedFile(
          await saveAnalysisReport({
            report: reportOption.value,
            period,
            format: formatOption.value,
          }),
        );
      });
    }
  };

  return (
    <Screen title="Export">
      <SelectField
        label="Report"
        value={report}
        options={[...exportReports]}
        onChange={setReport}
      />
      <SelectField
        label="Period"
        value={period}
        options={periods}
        onChange={setPeriod}
      />
      <SelectField
        label="Format"
        value={format}
        options={[...exportFormats]}
        onChange={setFormat}
      />
      {(report === 'FULL' || report === 'FORECASTING') && (
        <Text style={styles.note}>
          Forecasting uses today’s stock and a 14-day outlook for any selected
          month.
        </Text>
      )}
      <Button title="Export" loading={submitting} onPress={save} />
      {error && <Banner variant="error" message={error} />}
      {savedFile && <Banner variant="success" message={`Saved ${savedFile}`} />}
    </Screen>
  );
}

const styles = StyleSheet.create({
  note: {
    color: colors.muted,
    fontSize: fontSize.small,
    marginBottom: spacing.md,
  },
});
