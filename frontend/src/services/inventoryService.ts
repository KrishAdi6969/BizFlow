import { API_BASE_URL } from './authService';

export const API_URL = API_BASE_URL;

export type Auth = { token: string; businessId: number };

export type InventoryRow = {
  itemId: number;
  name: string;
  sku: string | null;
  unit: string;
  quantity: number;
  low: boolean;
};

export type Option = { id: number; name: string };

export type ItemInput = {
  name: string;
  sku: number; // pack size, e.g. 1 for a 1 kg bag
  categoryId: number;
  unit: string;
  quantity?: number; // used on create only
  minLevel: number;
  description?: string;
};

export type ItemDetail = {
  id: number;
  name: string;
  sku: string | null;
  description: string | null;
  categoryId: number;
  categoryName: string;
  unit: string;
  quantity: number;
  minLevel: number;
  low: boolean;
};

export type ReceiveStockInput = {
  quantity: number;
  supplier?: string;
  transactionDate: string; // YYYY-MM-DD
  unitCost: number;
};

export type RemovalReason = 'USED' | 'WASTED' | 'SOLD';

export type RemoveStockInput = {
  quantity: number;
  reason: RemovalReason;
  note?: string;
};

export type AdjustmentReason =
  | 'COUNT_CORRECTION'
  | 'DAMAGED'
  | 'EXPIRED'
  | 'LOST'
  | 'FOUND'
  | 'OTHER';

export type AdjustStockInput = {
  countedQuantity: number;
  reason: AdjustmentReason;
  note?: string;
};

export type StockTransaction = {
  id: number;
  itemId: number;
  itemName: string;
  unit: string;
  type: StockTransactionType;
  quantityChange: number;
  quantityBefore: number;
  quantityAfter: number;
  supplier: string | null;
  unitCost: number | null;
  reason: string | null;
  note: string | null;
  transactionDate: string;
  userId: number;
  createdAt: string;
};

export type StockTransactionType = 'OPENING' | 'RECEIVE' | 'REMOVE' | 'ADJUST';

export type StockHistoryEntry = {
  id: number;
  itemId: number;
  itemName: string;
  sku: string | null;
  unit: string;
  type: StockTransactionType;
  quantityChange: number;
  quantityBefore: number;
  quantityAfter: number;
  supplier: string | null;
  unitCost: number | null;
  reason: string | null;
  note: string | null;
  transactionDate: string; // YYYY-MM-DD
  createdAt: string;
  recordedBy: string;
};

export class SessionExpiredError extends Error {
  constructor() {
    super('Your session has expired. Please log in again.');
  }
}

type Params = Record<string, string | number | boolean | null | undefined>;

async function request<T>(
  method: 'GET' | 'POST' | 'PUT',
  path: string,
  auth: Auth,
  params: Params = {},
  body?: unknown,
): Promise<T> {
  // The backend still reads businessId from the query string, so send it too
  const merged: Params = { businessId: auth.businessId, ...params };

  const query = Object.entries(merged)
  .filter(([, v]) => v !== undefined && v !== null && v !== '')
  .map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(String(v))}`)
  .join('&');

  const res = await fetch(`${API_URL}${path}?${query}`, {
    method,
    headers: {
      Authorization: `Bearer ${auth.token}`,
      BUSINESS_ID: String(auth.businessId), // must match the business in the token
      ...(body ? { 'Content-Type': 'application/json' } : {}),
    },
    body: body ? JSON.stringify(body) : undefined,
  });

  const raw = await res.text();
  if (res.status === 401 || res.status === 403) {
    throw new SessionExpiredError();
  }

  let data: unknown = null;
  try {
    data = raw ? JSON.parse(raw) : null;
  } catch {
    data = null;
  }
  if (!res.ok) {
    throw new Error(inventoryErrorMessage(data));
  }
  return data as T;
}

function inventoryErrorMessage(data: unknown): string {
  if (typeof data === 'object' && data !== null) {
    if ('errorMessage' in data && typeof data.errorMessage === 'string') {
      return data.errorMessage;
    }
    if ('message' in data && typeof data.message === 'string') {
      return data.message;
    }
  }
  return 'Something went wrong.';
}

export const fetchItems = (
  auth: Auth,
  filters: { q: string; lowOnly: boolean; categoryId: number | null },
) => request<InventoryRow[]>('GET', '/api/inventory/items', auth, filters);

export const fetchCategories = (auth: Auth) =>
  request<Option[]>('GET', '/api/inventory/categories', auth);

/** Names must be unique within the business (ignoring case); a duplicate is rejected with a message. */
export const createCategory = (auth: Auth, name: string) =>
  request<Option>('POST', '/api/inventory/categories', auth, {}, { name });

export const fetchItem = (auth: Auth, id: number) =>
  request<ItemDetail>('GET', `/api/inventory/items/${id}`, auth);

export const createItem = (auth: Auth, input: ItemInput) =>
  request<ItemDetail>('POST', '/api/inventory/items', auth, {}, input);

export const updateItem = (auth: Auth, id: number, input: ItemInput) =>
  request<ItemDetail>('PUT', `/api/inventory/items/${id}`, auth, {}, input);

export const receiveStock = (auth: Auth, itemId: number, input: ReceiveStockInput) =>
  request<StockTransaction>('POST', `/api/inventory/items/${itemId}/receive`, auth, {}, input);

export const removeStock = (auth: Auth, itemId: number, input: RemoveStockInput) =>
  request<StockTransaction>('POST', `/api/inventory/items/${itemId}/remove`, auth, {}, input);

export const adjustStock = (auth: Auth, itemId: number, input: AdjustStockInput) =>
  request<StockTransaction>('POST', `/api/inventory/items/${itemId}/adjust`, auth, {}, input);

/** Newest first. Leave itemId out for the whole business's history. */
export const fetchHistory = (
  auth: Auth,
  filters: { itemId?: number; type?: StockTransactionType; page: number; size: number },
) => request<StockHistoryEntry[]>('GET', '/api/inventory/transactions', auth, filters);
