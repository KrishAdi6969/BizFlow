import { apiFetch } from './apiClient';

/** Response of GET /api/v1/expense/history/category */
export type ExpenseHistory = {
  /** e.g. "October 2026" */
  month: string;
  /** Totals keyed by backend category name, e.g. { INVENTORY: 1020, MAINTENANCE: 230 } */
  category: Record<string, number>;
  amount: number;
};

export type CreateOtherExpenseRequest = {
  /** Category typed by the user, e.g. "Utilities" */
  name: string;
  description: string;
  amount: number;
  /** `YYYY-MM-DD` */
  expenseDate: string;
};

/** Response item of GET /api/v1/expenses/others */
export type OtherExpense = {
  id: number;
  category: string;
  /** Category typed by the user, e.g. "Utilities" */
  name: string;
  description: string;
  amount: number;
  /** `YYYY-MM-DD` */
  expenseDate: string;
  userId: number;
};

export const expenseService = {
  /** Lists the business's "Others" expenses, newest first. */
  getOthers: async (): Promise<OtherExpense[]> => {
    const response = await apiFetch('/api/v1/expenses/others');
    return response.json();
  },

  /**
   * Fetches category totals for a month.
   * @param month in `YYYY-MM` format, as used by ExpensesContext
   */
  getHistory: async (month: string): Promise<ExpenseHistory> => {
    const response = await apiFetch(
      `/api/v1/expense/history/category?startDate=${month}-01`,
    );
    return response.json();
  },

  /** Saves an "Others" expense via POST /api/v1/expenses/others */
  addOther: async (request: CreateOtherExpenseRequest): Promise<void> => {
    await apiFetch('/api/v1/expenses/others', {
      method: 'POST',
      body: JSON.stringify(request),
    });
  },
};
