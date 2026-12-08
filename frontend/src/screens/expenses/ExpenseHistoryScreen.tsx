import { useEffect, useState } from 'react';
import { ActivityIndicator, StyleSheet, Text, View } from 'react-native';
import { Banner, Screen, SelectField } from '../../components';
import { ExpenseCategory, useExpenses } from '../../context/ExpensesContext';
import { ExpenseHistory, expenseService } from '../../services/expenseService';
import { cardRadius, colors, fontSize, shadows, spacing } from '../../theme';

const categories: ExpenseCategory[] = ['Inventory', 'Maintenance', 'Others'];
const months = Array.from({ length: 12 }, (_, month) => ({
  value: `2026-${String(month + 1).padStart(2, '0')}`,
  label: new Date(2026, month, 1).toLocaleDateString('en', {
    month: 'long',
    year: 'numeric',
  }),
}));
const formatAmount = (amount: number) =>
  amount.toLocaleString('en', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });

export function ExpenseHistoryScreen() {
  const { month: currentMonth } = useExpenses();
  const [month, setMonth] = useState(currentMonth);
  const [history, setHistory] = useState<ExpenseHistory>();
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string>();

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError(undefined);
    expenseService
      .getHistory(month)
      .then(result => !cancelled && setHistory(result))
      .catch(
        e =>
          !cancelled &&
          setError(
            e instanceof Error ? e.message : 'Unable to load expense history.',
          ),
      )
      .finally(() => !cancelled && setLoading(false));
    return () => {
      cancelled = true;
    };
  }, [month]);

  // Backend keys categories in upper case (INVENTORY, MAINTENANCE, OTHERS)
  const totals = categories.map(category => ({
    category,
    amount: Number(history?.category[category.toUpperCase()] ?? 0),
  }));

  return (
    <Screen title="History">
      <SelectField
        label="Month"
        value={month}
        options={months}
        onChange={setMonth}
      />
      {error && <Banner message={error} variant="error" />}
      {loading ? (
        <ActivityIndicator style={styles.loader} color={colors.text} />
      ) : (
        !error && (
          <>
            {totals.map(row => (
              <View key={row.category} style={styles.row}>
                <Text style={styles.label}>{row.category}</Text>
                <Text style={styles.label}>{formatAmount(row.amount)}</Text>
              </View>
            ))}
            <View style={styles.summary}>
              <Text style={styles.total}>
                Month total: {formatAmount(Number(history?.amount ?? 0))}
              </Text>
            </View>
          </>
        )
      )}
    </Screen>
  );
}

const styles = StyleSheet.create({
  loader: { marginVertical: spacing.lg },
  row: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    gap: spacing.sm,
    minHeight: 54,
    padding: spacing.md,
    backgroundColor: colors.white,
    borderWidth: 1,
    borderColor: colors.borderLight,
    borderRadius: cardRadius,
    marginBottom: spacing.sm,
    ...shadows.card,
  },
  label: { fontSize: fontSize.body, color: colors.text, fontWeight: '500' },
  summary: {
    alignItems: 'flex-end',
    borderTopWidth: 1,
    borderTopColor: colors.borderLight,
    marginTop: spacing.md,
    paddingVertical: spacing.md,
  },
  total: { fontSize: fontSize.button, fontWeight: '600', color: colors.text },
});
