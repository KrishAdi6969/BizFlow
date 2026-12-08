import { StyleSheet, View } from 'react-native';
import { Button, ListOption, Screen } from '../../components';
import { useAppNavigation } from '../../navigation/routes';
import { spacing } from '../../theme';

type Report = {
  title: string;
  route:
    | 'ProcurementSpending'
    | 'StockConsumption'
    | 'Forecast'
    | 'Anomalies'
    | 'SupplierComparison';
};

const REPORTS: Report[] = [
  { title: 'Procurement spending', route: 'ProcurementSpending' },
  { title: 'Stock consumption', route: 'StockConsumption' },
  { title: 'Forecasting', route: 'Forecast' },
  { title: 'Anomalies', route: 'Anomalies' },
  { title: 'Supplier comparison', route: 'SupplierComparison' },
];

/**
 * Analysis home: the list of reports a manager can open.
 * Reached from the Analysis card on the Home dashboard.
 */
export function AnalysisScreen() {
  const navigation = useAppNavigation();

  return (
    <Screen title="Analysis">
      {REPORTS.map(report => (
        <ListOption
          key={report.title}
          title={report.title}
          onPress={() => navigation.navigate(report.route)}
        />
      ))}

      <View style={styles.export}>
        <Button
          title="Export report"
          onPress={() => navigation.navigate('ExportReport')}
        />
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  export: { marginTop: spacing.lg },
});
