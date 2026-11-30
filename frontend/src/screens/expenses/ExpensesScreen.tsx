import { useApiResource } from '../../hooks/useApiResource';
import { ApiLoadState } from '../../components/ApiLoadState';
import { useCallback, useEffect, useRef, useState } from 'react';
import { RouteProp, useIsFocused, useRoute } from '@react-navigation/native';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { Banner, Button, Screen, SelectField } from '../../components';
import { useAuth } from '../../context/AuthContext';
import {
  Expense,
  ExpenseCategory,
  useExpenses,
} from '../../context/ExpensesContext';
import { RootStackParamList, useAppNavigation } from '../../navigation/routes';
import { expenseService } from '../../services/expenseService';
import { OtherExpenseForm } from './OtherExpenseForm';
import { colors, fontSize, radius, spacing } from '../../theme';

type Category = ExpenseCategory;
const categories: Category[] = ['Inventory', 'Maintenance', 'Others'];

function currentMonth(): string {
  const today = new Date();
  return `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(
    2,
    '0',
  )}`;
}

/** `2026-11` -> `November 2026` */
function monthLabel(value: string): string {
  return new Date(
    Number(value.slice(0, 4)),
    Number(value.slice(5)) - 1,
    1,
  ).toLocaleDateString('en', { month: 'long', year: 'numeric' });
}

/** Months with expenses plus the current and selected month, newest first. */
export function monthOptions(selected: string, withExpenses: string[] = []) {
  return [...new Set([selected, currentMonth(), ...withExpenses])]
    .sort()
    .reverse()
    .map(value => ({ value, label: monthLabel(value) }));
}

function editParams(
  expense: Expense,
): RootStackParamList['EditExpense'] | undefined {
  const {
    id,
    category,
    name,
    amount,
    description,
    purchaseDate,
    repairDate,
    expenseCategory,
    unitCost,
    quantity,
  } = expense;
  switch (category) {
    case 'Inventory':
      if (
        name !== undefined &&
        quantity !== undefined &&
        unitCost !== undefined &&
        purchaseDate
      ) {
        return { id, category, name, quantity, unitCost, date: purchaseDate };
      }
      break;
    case 'Maintenance':
      if (name !== undefined && repairDate) {
        return { id, category, name, amount, description, date: repairDate };
      }
      break;
    case 'Others':
      if (expenseCategory !== undefined && purchaseDate) {
        return {
          id,
          category,
          name: expenseCategory,
          amount,
          date: purchaseDate,
        };
      }
  }
}

export function ExpensesScreen() {
  const [category, setCategory] = useState<Category>('Inventory');
  const { month, setMonth } = useExpenses();
  const navigation = useAppNavigation();
  const focused = useIsFocused();
  const [others, setOthers] = useState<Expense[]>([]);
  const [othersError, setOthersError] = useState<string>();
  const { user } = useAuth();
  const route = useRoute<RouteProp<RootStackParamList, 'Expenses'>>();
  // Story #30: only owners and managers can view expenses.
  const canViewExpenses =
    !route.params?.previewDenied &&
    (user?.role === 'BUSINESS_OWNER' || user?.role === 'MANAGER');

  const load = useCallback(
    (signal: AbortSignal) =>
      expenseService.list(
        category === 'Maintenance' ? 'Maintenance' : 'Inventory',
        month,
        signal,
      ),
    [category, month],
  );
  const resource = useApiResource(
    category === 'Others' || !canViewExpenses ? null : load,
  );
  const loadMonths = useCallback(
    (signal: AbortSignal) => expenseService.months(signal),
    [],
  );
  const monthsResource = useApiResource(canViewExpenses ? loadMonths : null);
  const retryMonths = monthsResource.retry;
  const visible = category === 'Others' ? others : resource.data ?? [];
  const total = visible.reduce((sum, expense) => sum + expense.amount, 0);

  // Ignores a slower response for a month the user has already switched away from.
  const othersRequest = useRef(0);
  const loadOthers = useCallback(async () => {
    const request = ++othersRequest.current;
    try {
      const items = await expenseService.getOthers(month);
      if (request !== othersRequest.current) {
        return;
      }
      setOthers(
        items.map(item => {
          const [year, mm, dd] = item.expenseDate.split('-');
          return {
            id: String(item.id),
            category: 'Others',
            month: `${year}-${mm}`,
            description: item.description,
            amount: Number(item.amount),
            purchaseDate: `${dd}/${mm}/${year}`,
            expenseCategory: item.name,
          };
        }),
      );
      setOthersError(undefined);
    } catch (error) {
      if (request === othersRequest.current) {
        setOthersError((error as Error).message);
      }
    }
  }, [month]);

  useEffect(() => {
    if (focused && category === 'Others' && canViewExpenses) {
      loadOthers();
    }
  }, [focused, category, canViewExpenses, loadOthers]);

  const tabs = (
    <View style={styles.tabs}>
      {categories.map(tab => (
        <Pressable
          key={tab}
          accessibilityRole="tab"
          accessibilityLabel={tab}
          accessibilityState={{ selected: category === tab }}
          onPress={() => {
            setCategory(tab);
          }}
          style={[styles.tab, category === tab && styles.activeTab]}
        >
          <Text style={[styles.tabText, category === tab && styles.activeText]}>
            {tab}
          </Text>
        </Pressable>
      ))}
    </View>
  );

  // Every tab shows the same denied view, so the tabs stay visible above it.
  if (!canViewExpenses) {
    return (
      <Screen title="Expenses">
        {tabs}
        <View style={styles.denied}>
          <View style={styles.lock}>
            <Text style={styles.lockText}>LOCK</Text>
          </View>
          <Text style={styles.deniedTitle}>Access denied</Text>
          <Text style={styles.deniedText}>
            Only owners and managers can view expenses.
          </Text>
          <Button
            title="Back to home"
            variant="outline"
            onPress={() => navigation.navigate('Home')}
          />
        </View>
      </Screen>
    );
  }

  return (
    <Screen title="Expenses">
      {tabs}
      <SelectField
        label="Month"
        value={month}
        options={monthOptions(month, monthsResource.data)}
        onChange={setMonth}
      />
      {category !== 'Others' && <ApiLoadState {...resource} />}
      {visible.map(expense => {
        const edit = editParams(expense);
        return (
          <View key={expense.id} style={styles.row}>
            <View style={styles.details}>
              {category !== 'Inventory' && (
                <Text style={styles.description}>
                  {expense.name ?? expense.expenseCategory}
                </Text>
              )}
              <Text style={styles.description}>{expense.description}</Text>
              {expense.repairDate && (
                <Text style={styles.repairDate}>
                  Repair date: {expense.repairDate}
                </Text>
              )}
              {expense.purchaseDate && (
                <Text style={styles.repairDate}>
                  {category === 'Inventory' ? 'Purchase date' : 'Date'}:{' '}
                  {expense.purchaseDate}
                </Text>
              )}
            </View>
            <Text style={styles.amount}>{expense.amount.toFixed(2)}</Text>
            {edit && (
              <Pressable
                accessibilityRole="button"
                accessibilityLabel={`Edit expense for ${edit.name}`}
                onPress={() => navigation.navigate('EditExpense', edit)}
                style={styles.editAction}
              >
                <Text style={styles.activeText}>Edit</Text>
              </Pressable>
            )}
          </View>
        );
      })}
      {category === 'Others' && othersError && (
        <Banner message={othersError} variant="error" />
      )}
      {visible.length === 0 &&
        (category === 'Others'
          ? !othersError
          : !resource.loading && !resource.error) && (
          <Text style={styles.hint}>No expenses for this month.</Text>
        )}
      {category === 'Inventory' && (
        <Text style={styles.hint}>Qty from inventory (read-only)</Text>
      )}
      {category === 'Inventory' && !resource.loading && !resource.error && (
        <View style={styles.summary}>
          <Text style={styles.total}>Total: {total.toFixed(2)}</Text>
          <Text style={styles.hint}>DD/MM/YYYY</Text>
        </View>
      )}
      {category === 'Others' ? (
        <OtherExpenseForm
          onAdded={() => {
            loadOthers();
            retryMonths();
          }}
        />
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
      <Button
        title="History"
        variant="outline"
        onPress={() => navigation.navigate('ExpenseHistory')}
      />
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
  editAction: { padding: spacing.sm },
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
  denied: { marginTop: 75 },
  lock: {
    alignSelf: 'center',
    alignItems: 'center',
    justifyContent: 'center',
    width: 64,
    height: 64,
    borderWidth: 2,
    borderColor: colors.border,
    borderRadius: 12,
    backgroundColor: colors.inputBackground,
  },
  lockText: { fontSize: 13, fontWeight: '600', color: colors.muted },
  deniedTitle: {
    marginTop: spacing.xl,
    textAlign: 'center',
    fontSize: 18,
    fontWeight: '600',
    color: colors.text,
  },
  deniedText: {
    marginTop: spacing.sm,
    marginBottom: spacing.xxl,
    textAlign: 'center',
    fontSize: 13,
    color: colors.muted,
  },
});
