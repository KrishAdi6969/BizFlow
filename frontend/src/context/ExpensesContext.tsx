import { createContext, ReactNode, useContext, useState } from 'react';

export type ExpenseCategory = 'Inventory' | 'Maintenance' | 'Others';
export type Expense = {
  id: string;
  category: ExpenseCategory;
  month: string;
  description: string;
  amount: number;
  purchaseDate?: string;
  repairDate?: string;
  equipmentId?: string;
  expenseCategory?: string;
};
// Replace these fixtures with inventory API data when available.
export const inventoryItems = [
  { id: 'flour', name: 'Flour', quantity: 20 },
  { id: 'oil', name: 'Olive oil', quantity: 12 },
];
// Equipment options are provisional until the client confirms the source.
export const equipmentItems = [
  { id: 'oven', name: 'Oven' },
  { id: 'fridge', name: 'Fridge' },
];
export const otherExpenseCategories = [
  'Utilities',
  'Cleaning',
  'Transport',
  'Miscellaneous',
];
const initialExpenses: Expense[] = [
  {
    id: 'oven-repair',
    category: 'Maintenance',
    month: '2026-10',
    description: 'Oven repair',
    amount: 120,
    repairDate: '02/10/2026',
    equipmentId: 'oven',
  },
  {
    id: 'fridge-service',
    category: 'Maintenance',
    month: '2026-09',
    description: 'Fridge service',
    amount: 80,
    repairDate: '15/09/2026',
    equipmentId: 'fridge',
  },
  {
    id: 'internet',
    category: 'Others',
    month: '2026-10',
    description: 'Internet bill',
    amount: 60,
    purchaseDate: '01/10/2026',
    expenseCategory: 'Utilities',
  },
  {
    id: 'cleaning',
    category: 'Others',
    month: '2026-10',
    description: 'Cleaning supplies',
    amount: 35,
    purchaseDate: '01/10/2026',
    expenseCategory: 'Cleaning',
  },

  {
    id: 'flour',
    category: 'Inventory',
    month: '2026-10',
    description: 'Flour   20 x 2.50',
    amount: 50,
  },
  {
    id: 'oil',
    category: 'Inventory',
    month: '2026-10',
    description: 'Olive oil   12 x 8.00',
    amount: 96,
  },
];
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
  const [month, setMonth] = useState('2026-10');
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
