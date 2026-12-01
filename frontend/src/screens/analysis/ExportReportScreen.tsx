import { useState } from 'react';
import { Text } from 'react-native';
import { Button, Screen, SelectField } from '../../components';

const reports = [
  { label: 'Full intelligence', value: 'FULL' },
  { label: 'Procurement spending', value: 'PROCUREMENT_SPENDING' },
  { label: 'Stock consumption', value: 'STOCK_CONSUMPTION' },
  { label: 'Supplier comparison', value: 'SUPPLIER_COMPARISON' },
  { label: 'Forecasting', value: 'FORECASTING' },
  { label: 'Anomalies', value: 'ANOMALIES' },
];
const formats = [{ label: 'PDF', value: 'PDF' }, { label: 'CSV', value: 'CSV' }];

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
  const [report, setReport] = useState(reports[0].value);
  const [period, setPeriod] = useState(periods[0].value);
  const [format, setFormat] = useState(formats[0].value);

  return (
    <Screen title="Export">
      <SelectField label="Report" value={report} options={reports} onChange={setReport} />
      <SelectField label="Period" value={period} options={periods} onChange={setPeriod} />
      <SelectField label="Format" value={format} options={formats} onChange={setFormat} />
      <Button title="Export" disabled onPress={() => {}} />
      <Text>Report downloads are currently unavailable.</Text>
    </Screen>
  );
}
