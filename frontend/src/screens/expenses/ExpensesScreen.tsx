import { useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { Button, Screen, SelectField, TextField } from '../../components';
import { ExpenseCategory, useExpenses } from '../../context/ExpensesContext';
import { useAppNavigation } from '../../navigation/routes';
import { useForm } from '../../hooks/useForm';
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
  const { expenses, addExpense, month, setMonth } = useExpenses();
  const navigation = useAppNavigation();
  const [adding, setAdding] = useState(false);
  const visible = expenses.filter(
    expense => expense.category === category && expense.month === month,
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
              setAdding(false);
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
          setAdding(false);
        }}
      />
      {visible.map(expense => (
        <View key={expense.id} style={styles.row}>
          <Text style={styles.description}>{expense.description}</Text>
          <Text style={styles.amount}>{expense.amount.toFixed(2)}</Text>
        </View>
      ))}
      {visible.length === 0 && (
        <Text style={styles.hint}>No expenses for this month.</Text>
      )}
      {category === 'Inventory' && (
        <Text style={styles.hint}>Qty from inventory (read-only)</Text>
      )}
      <View style={styles.summary}>
        <Text style={styles.total}>Total: {total.toFixed(2)}</Text>
        <Text style={styles.hint}>DD/MM/YYYY</Text>
      </View>
      <Text style={styles.notice}>
        Preview data. Added expenses are kept for this signed-in session only.
      </Text>
      {adding ? (
        <ExpenseForm
          onCancel={() => setAdding(false)}
          onSave={(description, amount) => {
            addExpense({ category, month, description, amount });
            setAdding(false);
          }}
        />
      ) : (
        <Button
          title="+ Add expense"
          onPress={() => {
            if (category === 'Inventory') {
              navigation.navigate('AddInventoryExpense');
            } else {
              setAdding(true);
            }
          }}
        />
      )}
    </Screen>
  );
}

function ExpenseForm({
  onCancel,
  onSave,
}: {
  onCancel: () => void;
  onSave: (description: string, amount: number) => void;
}) {
  const { field, handleSubmit, submitting } = useForm(
    { description: '', amount: '' },
    values => ({
      description: values.description.trim()
        ? undefined
        : 'Enter a description.',
      amount:
        /^\d+(\.\d{1,2})?$/.test(values.amount) &&
        Number.isFinite(Number(values.amount)) &&
        Number(values.amount) > 0
          ? undefined
          : 'Enter a positive amount with up to two decimal places.',
    }),
  );
  return (
    <View>
      <TextField label="Description" {...field('description')} />
      <TextField
        label="Amount"
        keyboardType="decimal-pad"
        {...field('amount')}
      />
      <Button
        title="Save expense"
        loading={submitting}
        onPress={handleSubmit(async values => {
          onSave(values.description.trim(), Number(values.amount));
        })}
      />
      <View style={styles.gap} />
      <Button title="Cancel" variant="outline" onPress={onCancel} />
    </View>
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
  description: {
    flex: 1,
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
  gap: { height: spacing.sm },
});
