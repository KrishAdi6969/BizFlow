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

const legacyExpenseService = {
  /**
   * Lists the business's "Others" expenses, newest first.
   * @param month optional `YYYY-MM`; when given, only that month's expenses are returned
   */
  getOthers: async (month?: string): Promise<OtherExpense[]> => {
    const response = await apiFetch(
      `/api/v1/expenses/others${
        month ? `?month=${encodeURIComponent(month)}` : ''
      }`,
    );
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

import { requestJson } from './apiClient';
import type { Expense } from '../context/ExpensesContext';

export type LinkedCategory = 'Inventory' | 'Maintenance';
export type InventoryOption = { id: number; name: string; quantity: number };
export type EquipmentOption = {
  id: number;
  name: string;
  /** Latest repair date from the Analysis page, `DD/MM/YYYY`; absent until recorded. */
  lastRepairDate?: string;
};
const root = '/api/v1/expenses';
type ExpenseUpdate = { expenseDate: string } & (
  | { category: 'Inventory'; unitCost: number }
  | { category: 'Maintenance'; amount: number; description: string }
  | { category: 'Others'; amount: number }
);

function record(value: unknown): Record<string, unknown> {
  if (!value || typeof value !== 'object') {
    throw new Error('Invalid expense API response.');
  }
  return value as Record<string, unknown>;
}
function text(value: unknown): string {
  if (typeof value !== 'string') {
    throw new Error('Invalid expense API text.');
  }
  return value;
}
function number(value: unknown): number {
  if (
    (typeof value !== 'number' && typeof value !== 'string') ||
    value === '' ||
    !Number.isFinite(Number(value))
  ) {
    throw new Error('Invalid expense API number.');
  }
  return Number(value);
}
function array(value: unknown): unknown[] {
  if (!Array.isArray(value)) {
    throw new Error('Invalid expense API list.');
  }
  return value;
}
export function displayDate(iso: string): string {
  return iso.split('-').reverse().join('/');
}
export function apiDate(display: string): string {
  return display.split('/').reverse().join('-');
}
function expense(value: unknown): Expense {
  const item = record(value);
  const category =
    item.category === 'INVENTORY'
      ? 'Inventory'
      : item.category === 'MAINTENANCE'
      ? 'Maintenance'
      : undefined;
  if (!category) {
    throw new Error('Unexpected expense category.');
  }
  const name = text(item.name);
  const date = displayDate(text(item.expenseDate));
  const inventory =
    category === 'Inventory'
      ? { quantity: number(item.quantity), unitCost: number(item.unitCost) }
      : undefined;
  return {
    id: String(number(item.id)),
    category,
    name,
    month: text(item.month),
    amount: number(item.amount),
    description: inventory
      ? `${name}   ${inventory.quantity} x ${inventory.unitCost.toFixed(2)}`
      : text(item.description),
    ...(inventory
      ? { purchaseDate: date, ...inventory }
      : { repairDate: date, equipmentId: String(number(item.equipmentId)) }),
  };
}
export const expenseService = {
  ...legacyExpenseService,
  async update(
    id: string,
    { category, ...body }: ExpenseUpdate,
  ): Promise<void> {
    await requestJson(
      `${root}/${category.toUpperCase()}/${encodeURIComponent(id)}`,
      {
        method: 'PUT',
        body: JSON.stringify(body),
      },
    );
  },
  async list(
    category: LinkedCategory,
    month?: string,
    signal?: AbortSignal,
  ): Promise<Expense[]> {
    return array(
      await requestJson(
        `${root}?category=${category.toUpperCase()}${
          month ? `&month=${encodeURIComponent(month)}` : ''
        }`,
        { signal },
      ),
    ).map(expense);
  },
  /** Months (`YYYY-MM`, newest first) in which the business has any expense. */
  async months(signal?: AbortSignal): Promise<string[]> {
    return array(await requestJson(`${root}/months`, { signal })).map(text);
  },
  async inventoryOptions(signal?: AbortSignal): Promise<InventoryOption[]> {
    return array(
      await requestJson(`${root}/options/inventory`, { signal }),
    ).map(value => {
      const item = record(value);
      return {
        id: number(item.id),
        name: text(item.name),
        quantity: number(item.quantity),
      };
    });
  },
  async equipmentOptions(signal?: AbortSignal): Promise<EquipmentOption[]> {
    return array(
      await requestJson(`${root}/options/equipment`, { signal }),
    ).map(value => {
      const item = record(value);
      return {
        id: number(item.id),
        name: text(item.name),
        ...(item.lastRepairDate == null
          ? {}
          : { lastRepairDate: displayDate(text(item.lastRepairDate)) }),
      };
    });
  },
  async createInventory(body: {
    inventoryItemId: number;
    unitCost: number;
    purchaseDate: string;
  }): Promise<Expense> {
    return expense(
      await requestJson(`${root}/inventory`, {
        method: 'POST',
        body: JSON.stringify(body),
      }),
    );
  },
  /** The repair date is not sent: the backend uses the equipment's latest repair date. */
  async createMaintenance(body: {
    equipmentId: number;
    amount: number;
    description: string;
  }): Promise<Expense> {
    return expense(
      await requestJson(`${root}/maintenance`, {
        method: 'POST',
        body: JSON.stringify(body),
      }),
    );
  },
};
