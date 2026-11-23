import { StyleSheet, Text, View } from 'react-native';
import { Button, Description, ListOption, Screen } from '../../components';
import { useAppNavigation } from '../../navigation/routes';
import { colors, radius, spacing } from '../../theme';

/**
 * Analysis and business intelligence view displaying performance metrics,
 * inventory trend forecasts, and procurement summaries.
 */
export function AnalysisScreen() {
  const navigation = useAppNavigation();

  return (
    <Screen title="Analysis">
      <Description>
        View intelligent trends, cash flow forecasts, and procurement analytics.
      </Description>

      <View style={styles.card}>
        <Text style={styles.cardTitle}>Analytics Overview</Text>
        <Text style={styles.cardBody}>
          Interactive charts and business intelligence metrics will display here as reporting endpoints are wired.
        </Text>
      </View>

      <View style={styles.reports}>
        <ListOption
          title="Procurement Spending"
          onPress={() => navigation.navigate('ProcurementSpending')}
        />
      </View>

      <View style={styles.actionContainer}>
        <Button
          title="Back to Dashboard"
          variant="outline"
          onPress={() => navigation.navigate('Home')}
        />
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  card: {
    backgroundColor: colors.inputBackground,
    borderRadius: radius,
    borderWidth: 1,
    borderColor: colors.border,
    padding: spacing.lg,
    marginTop: spacing.md,
  },
  cardTitle: {
    fontSize: 16,
    fontWeight: '600',
    color: colors.text,
    marginBottom: spacing.xs,
  },
  cardBody: {
    fontSize: 14,
    color: colors.muted,
    lineHeight: 20,
  },
  reports: {
    marginTop: spacing.lg,
  },
  actionContainer: {
    marginTop: spacing.xl,
  },
});
