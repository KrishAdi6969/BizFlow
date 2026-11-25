import { createContext, ReactNode, useContext, useState } from 'react';

export type ExpenseCategory = 'Inventory' | 'Maintenance' | 'Others';
export type Expense = {
  id: string;
  category: ExpenseCategory;
  month: string;
  description: string;
  name?: string;
  amount: number;
  purchaseDate?: string;
  quantity?: number;
  unitCost?: number;
  repairDate?: string;
  equipmentId?: string;
  expenseCategory?: string;
};
export const otherExpenseCategories = [
  'Utilities',
  'Cleaning',
  'Transport',
  'Miscellaneous',
];
const initialExpenses: Expense[] = [];
type ExpenseContextValue = {
  expenses: Expense[];
  addExpense: (expense: Omit<Expense, 'id'>) => void;
  month: string;
  setMonth: (month: string) => void;
};
const ExpenseContext = createContext<ExpenseContextValue | undefined>(
  undefined,
);

export function ExpensesProvider({ children }: { children: ReactNode }) {
  const [expenses, setExpenses] = useState(initialExpenses);
  const [month, setMonth] = useState(
    `${new Date().getFullYear()}-${String(new Date().getMonth() + 1).padStart(
      2,
      '0',
    )}`,
  );
  return (
    <ExpenseContext.Provider
      value={{
        expenses,
        month,
        setMonth,
        addExpense: expense => {
          setExpenses(current => [
            ...current,
            { ...expense, id: `expense-${Date.now()}-${current.length}` },
          ]);
        },
      }}
    >
      {children}
    </ExpenseContext.Provider>
  );
}

export function useExpenses() {
  const context = useContext(ExpenseContext);
  if (!context) {
    throw new Error('useExpenses must be used inside ExpensesProvider');
  }
  return context;
}
