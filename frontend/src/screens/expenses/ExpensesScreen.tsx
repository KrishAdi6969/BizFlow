import { useApiResource } from '../../hooks/useApiResource';
import { ApiLoadState } from '../../components/ApiLoadState';
import { useCallback, useEffect, useRef, useState } from 'react';
import { RouteProp, useIsFocused, useRoute } from '@react-navigation/native';
import { Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { Banner, Button, Screen, SelectField } from '../../components';
import { useAuth } from '../../context/AuthContext';
import {
  Expense,
  ExpenseCategory,
  useExpenses,
} from '../../context/ExpensesContext';
import { RootStackParamList, useAppNavigation } from '../../navigation/routes';
import { useResponsive } from '../../hooks/useResponsive';
import { expenseService } from '../../services/expenseService';
import { OtherExpenseForm } from './OtherExpenseForm';
import { cardRadius, colors, fontSize, shadows, spacing } from '../../theme';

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
  const { isTablet } = useResponsive();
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

  // Pin tabs, filters, and footer actions on list tabs (and on tablets for Others)
  // so only the expense rows scroll; phones scroll the full page on Others for keyboard room.
  const useFixedScroll = category !== 'Others' || isTablet;

  const expenseItems = (
    <>
      {visible.map(expense => {
        const edit = editParams(expense);
        return (
          <View key={expense.id} testID="expense-list-item" style={styles.row}>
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
    </>
  );

  const expenseList = useFixedScroll ? (
    <ScrollView
      testID="expense-list-scroll"
      style={styles.listScroll}
      contentContainerStyle={styles.list}
      keyboardShouldPersistTaps="handled"
    >
      {expenseItems}
    </ScrollView>
  ) : (
    <View style={styles.list}>{expenseItems}</View>
  );

  return (
    <Screen title="Expenses" scroll={!useFixedScroll}>
      {tabs}
      <SelectField
        label="Month"
        value={month}
        options={monthOptions(month, monthsResource.data)}
        onChange={setMonth}
      />
      {category !== 'Others' && <ApiLoadState {...resource} />}
      {category === 'Others' ? (
        /* On tablets, place the Add Other Expense form beside the single-column list */
        <View
          testID="expenses-others-layout"
          style={[styles.splitLayout, isTablet && styles.splitLayoutTablet]}
        >
          <View style={[styles.formCard, isTablet && styles.formPaneTablet]}>
            <OtherExpenseForm
              onAdded={() => {
                loadOthers();
                retryMonths();
              }}
            />
          </View>
          <View style={isTablet ? styles.listPaneTablet : undefined}>
            {expenseList}
          </View>
        </View>
      ) : (
        expenseList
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
      <View style={[styles.actions, isTablet && styles.actionsRow]}>
        {category !== 'Others' ? (
          <View style={isTablet ? styles.actionCell : undefined}>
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
          </View>
        ) : null}
        <View style={isTablet ? styles.actionCell : undefined}>
          <Button
            title="History"
            variant="outline"
            onPress={() => navigation.navigate('ExpenseHistory')}
          />
        </View>
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  tabs: {
    flexDirection: 'row',
    backgroundColor: colors.white,
    borderRadius: cardRadius,
    borderWidth: 1,
    borderColor: colors.borderLight,
    marginBottom: spacing.md,
    overflow: 'hidden',
  },
  tab: {
    flex: 1,
    alignItems: 'center',
    paddingVertical: spacing.md,
    borderBottomWidth: 3,
    borderBottomColor: 'transparent',
  },
  activeTab: { borderBottomColor: colors.primary },
  tabText: { fontSize: fontSize.small, color: colors.muted, fontWeight: '500' },
  activeText: { color: colors.primary, fontWeight: '600' },
  splitLayout: { gap: spacing.lg },
  splitLayoutTablet: { flex: 1, flexDirection: 'row', alignItems: 'stretch' },
  formPaneTablet: { width: 340, alignSelf: 'flex-start' },
  listPaneTablet: { flex: 1 },
  listScroll: { flex: 1 },
  list: { gap: spacing.sm, paddingBottom: spacing.sm },
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.sm,
    minHeight: 54,
    padding: spacing.md,
    backgroundColor: colors.white,
    borderWidth: 1,
    borderColor: colors.borderLight,
    borderRadius: cardRadius,
    ...shadows.card,
  },
  details: { flex: 1, gap: spacing.xs },
  editAction: { padding: spacing.sm },
  repairDate: { fontSize: fontSize.small, color: colors.muted },
  description: {
    fontSize: fontSize.body,
    color: colors.text,
    fontWeight: '500',
  },
  amount: { fontSize: fontSize.body, color: colors.text, fontWeight: '600' },
  hint: { fontSize: fontSize.small, color: colors.muted, marginTop: spacing.xs },
  summary: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    gap: spacing.sm,
    borderTopWidth: 1,
    borderTopColor: colors.borderLight,
    marginTop: spacing.lg,
    paddingVertical: spacing.md,
  },
  total: { fontSize: fontSize.button, fontWeight: '600', color: colors.text },
  formCard: {
    width: '100%',
    backgroundColor: colors.white,
    borderWidth: 1,
    borderColor: colors.borderLight,
    borderRadius: cardRadius,
    padding: spacing.lg,
    ...shadows.card,
  },
  actions: { marginTop: spacing.md, gap: spacing.sm },
  actionsRow: { flexDirection: 'row' },
  actionCell: { flex: 1 },
  denied: { marginTop: 75 },
  lock: {
    alignSelf: 'center',
    alignItems: 'center',
    justifyContent: 'center',
    width: 64,
    height: 64,
    borderWidth: 2,
    borderColor: colors.border,
    borderRadius: cardRadius,
    backgroundColor: colors.white,
    ...shadows.card,
  },
  lockText: { fontSize: fontSize.small, fontWeight: '600', color: colors.muted },
  deniedTitle: {
    marginTop: spacing.xl,
    textAlign: 'center',
    fontSize: fontSize.title,
    fontWeight: '600',
    color: colors.text,
  },
  deniedText: {
    marginTop: spacing.sm,
    marginBottom: spacing.xxl,
    textAlign: 'center',
    fontSize: fontSize.body,
    color: colors.muted,
  },
});
