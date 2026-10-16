import { useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { Button, Screen, SelectField } from '../../components';
import { ExpenseCategory, useExpenses } from '../../context/ExpensesContext';
import { useAppNavigation } from '../../navigation/routes';
import { OtherExpenseForm } from './OtherExpenseForm';
import { colors, fontSize, radius, spacing } from '../../theme';

type Category = ExpenseCategory;
const categories: Category[] = ['Inventory', 'Maintenance', 'Others'];
const months = Array.from({ length: 12 }, (_, month) => ({
  value: `2026-${String(month + 1).padStart(2, '0')}`,
  label: new Date(2026, month, 1).toLocaleDateString('en', {
    month: 'long',
    year: 'numeric',
  }),
}));

export function ExpensesScreen() {
  const [category, setCategory] = useState<Category>('Inventory');
  const { expenses, month, setMonth } = useExpenses();
  const navigation = useAppNavigation();
  const visible = expenses.filter(
    expense =>
      expense.category === category &&
      (category !== 'Inventory' || expense.month === month),
  );
  const total = visible.reduce((sum, expense) => sum + expense.amount, 0);

  return (
    <Screen title="Expenses">
      <View style={styles.tabs}>
        {categories.map(tab => (
          <Pressable
            key={tab}
            accessibilityRole="tab"
            accessibilityState={{ selected: category === tab }}
            onPress={() => {
              setCategory(tab);
            }}
            style={[styles.tab, category === tab && styles.activeTab]}
          >
            <Text
              style={[styles.tabText, category === tab && styles.activeText]}
            >
              {tab}
            </Text>
          </Pressable>
        ))}
      </View>
      {category === 'Inventory' && (
        <SelectField
          label="Month"
          value={month}
          options={[
            ...new Set([
              ...months.map(option => option.value),
              ...expenses.map(expense => expense.month),
            ]),
          ]
            .sort()
            .map(value => ({
              value,
              label: new Date(
                Number(value.slice(0, 4)),
                Number(value.slice(5)) - 1,
                1,
              ).toLocaleDateString('en', { month: 'long', year: 'numeric' }),
            }))}
          onChange={value => {
            setMonth(value);
          }}
        />
      )}
      {visible.map(expense => (
        <View key={expense.id} style={styles.row}>
          <View style={styles.details}>
            <Text style={styles.description}>{expense.description}</Text>
            {expense.repairDate && (
              <Text style={styles.repairDate}>
                Repair date: {expense.repairDate} (read-only)
              </Text>
            )}
          </View>
          <Text style={styles.amount}>{expense.amount.toFixed(2)}</Text>
        </View>
      ))}
      {visible.length === 0 && (
        <Text style={styles.hint}>
          {category === 'Inventory'
            ? 'No expenses for this month.'
            : 'No expenses yet.'}
        </Text>
      )}
      {category === 'Inventory' && (
        <Text style={styles.hint}>Qty from inventory (read-only)</Text>
      )}
      {category === 'Inventory' && (
        <View style={styles.summary}>
          <Text style={styles.total}>Total: {total.toFixed(2)}</Text>
          <Text style={styles.hint}>DD/MM/YYYY</Text>
        </View>
      )}
      <Text style={styles.notice}>
        Preview data. Added expenses are kept for this signed-in session only.
      </Text>
      {category === 'Others' ? (
        <OtherExpenseForm />
      ) : (
        <Button
          title={
            category === 'Maintenance'
              ? '+ Add maintenance expense'
              : '+ Add expense'
          }
          onPress={() =>
            navigation.navigate(
              category === 'Maintenance'
                ? 'AddMaintenanceExpense'
                : 'AddInventoryExpense',
            )
          }
        />
      )}
    </Screen>
  );
}

const styles = StyleSheet.create({
  tabs: {
    flexDirection: 'row',
    borderBottomWidth: 1,
    borderBottomColor: colors.border,
    marginBottom: spacing.md,
  },
  tab: {
    flex: 1,
    alignItems: 'center',
    paddingVertical: spacing.md,
    borderBottomWidth: 3,
    borderBottomColor: colors.white,
  },
  activeTab: { borderBottomColor: colors.primary },
  tabText: { fontSize: fontSize.small, color: colors.muted, fontWeight: '500' },
  activeText: { color: colors.primary, fontWeight: '600' },
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.sm,
    minHeight: 50,
    padding: spacing.md,
    backgroundColor: colors.inputBackground,
    borderRadius: radius,
    marginBottom: spacing.sm,
  },
  details: { flex: 1, gap: spacing.sm },
  repairDate: { fontSize: fontSize.small, color: colors.muted },
  description: {
    fontSize: fontSize.body,
    color: colors.text,
    fontWeight: '500',
  },
  amount: { fontSize: fontSize.body, color: colors.text, fontWeight: '500' },
  hint: { fontSize: fontSize.small, color: colors.muted },
  summary: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    gap: spacing.sm,
    borderTopWidth: 1,
    borderTopColor: colors.border,
    marginTop: spacing.xl,
    paddingVertical: spacing.md,
  },
  total: { fontSize: fontSize.button, fontWeight: '600', color: colors.text },
  notice: {
    fontSize: fontSize.small,
    color: colors.muted,
    marginBottom: spacing.md,
  },
});
