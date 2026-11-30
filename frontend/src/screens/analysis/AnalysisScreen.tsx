import { StyleSheet, View } from 'react-native';
import { Button, ListOption, Screen } from '../../components';
import { RootStackParamList, useAppNavigation } from '../../navigation/routes';
import { spacing } from '../../theme';

type Report = {
  title: string;
  /** Screen to open; reports without one are not built yet and do nothing when tapped. */
  route?: keyof RootStackParamList;
};

const REPORTS: Report[] = [
  { title: 'Procurement spending', route: 'ProcurementSpending' },
  { title: 'Stock consumption', route: 'StockConsumption' },
  { title: 'Forecasting', route: 'Forecast' },
  { title: 'Anomalies', route: 'Anomalies' },
  // TODO: add each route once its screen exists
  { title: 'Supplier comparison' },
  { title: 'Equipment reference', route: 'EquipmentReference' },
];

/**
 * Analysis home: the list of reports a manager can open.
 * Reached from the Analysis card on the Home dashboard.
 */
export function AnalysisScreen() {
  const navigation = useAppNavigation();

  const open = (report: Report) => {
    if (
      report.route === 'ProcurementSpending' ||
      report.route === 'StockConsumption' ||
      report.route === 'Anomalies' ||
      report.route === 'Forecast' ||
      report.route === 'EquipmentReference'
    ) {
      navigation.navigate(report.route);
    }
  };

  return (
    <Screen title="Analysis">
      {REPORTS.map(report => (
        <ListOption key={report.title} title={report.title} onPress={() => open(report)} />
      ))}

      <View style={styles.export}>
        {/* TODO: wire report export */}
        <Button title="Export report" onPress={() => {}} />
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  export: { marginTop: spacing.lg },
});
