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
