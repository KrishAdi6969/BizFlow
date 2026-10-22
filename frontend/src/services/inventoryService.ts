export const API_URL = 'http://192.168.2.190:9090';

export type InventoryRow = {
  itemId: number;
  name: string;
  unit: string;
  quantity: number;
  low: boolean;
};

export type Option = { id: number; name: string };

type Params = Record<string, string | number | boolean | null | undefined>;

async function get<T>(path: string, params: Params, token: string): Promise<T> {
  const query = Object.entries(params)
    .filter(([, v]) => v !== undefined && v !== null && v !== '')
    .map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(String(v))}`)
    .join('&');

  const res = await fetch(`${API_URL}${path}?${query}`, {
    headers: { Authorization: `Bearer ${token}` },
  });

  if (res.status === 401 || res.status === 403) {
    throw new Error('Your session has expired. Please log in again.');
  }
  if (!res.ok) throw new Error('Could not load inventory.');
  return res.json();
}

export function fetchItems(
  token: string,
  businessId: number,
  filters: { q: string; lowOnly: boolean; categoryId: number | null },
) {
  return get<InventoryRow[]>(
    '/api/inventory/items',
    { businessId, q: filters.q, lowOnly: filters.lowOnly, categoryId: filters.categoryId },
    token,
  );
}

export function fetchCategories(token: string, businessId: number) {
  return get<Option[]>('/api/inventory/categories', { businessId }, token);
}