import {
  API_URL, adjustStock, createCategory, createItem, fetchCategories, fetchHistory,
  fetchItem, fetchItems, receiveStock, removeStock, SessionExpiredError, updateItem,
} from '../inventoryService';

const auth = { token: 'token', businessId: 7 };
const item = { name: 'Flour', sku: 1, categoryId: 2, unit: 'kg', minLevel: 3 };
const receipt = { quantity: 5, transactionDate: '2026-11-20', unitCost: 2.5 };
const removal = { quantity: 1, reason: 'USED' as const };
const adjustment = { countedQuantity: 0, reason: 'COUNT_CORRECTION' as const };
let fetchMock: jest.SpyInstance;

beforeEach(() => {
  fetchMock = jest.spyOn(globalThis, 'fetch');
});

afterEach(() => {
  jest.restoreAllMocks();
});

function respond(status: number, body: string) {
  fetchMock.mockResolvedValueOnce({ status, ok: status >= 200 && status < 300, text: async () => body });
}

test.each([
  { call: () => fetchCategories(auth), method: 'GET', path: '/categories' },
  { call: () => createCategory(auth, 'Baking'), method: 'POST', path: '/categories', body: { name: 'Baking' } },
  { call: () => fetchItem(auth, 5), method: 'GET', path: '/items/5' },
  { call: () => createItem(auth, item), method: 'POST', path: '/items', body: item },
  { call: () => updateItem(auth, 5, item), method: 'PUT', path: '/items/5', body: item },
  { call: () => receiveStock(auth, 5, receipt), method: 'POST', path: '/items/5/receive', body: receipt },
  { call: () => removeStock(auth, 5, removal), method: 'POST', path: '/items/5/remove', body: removal },
  { call: () => adjustStock(auth, 5, adjustment), method: 'POST', path: '/items/5/adjust', body: adjustment },
])('sends $method $path with the business and authentication headers', async ({ call, method, path, body }) => {
  const result = method === 'GET' && path === '/categories' ? [] : { id: 5 };
  respond(200, JSON.stringify(result));
  await expect(call()).resolves.toEqual(result);
  expect(fetchMock).toHaveBeenCalledWith(`${API_URL}/api/inventory${path}?businessId=7`, {
    method,
    headers: {
      Authorization: 'Bearer token',
      BUSINESS_ID: '7',
      ...(body ? { 'Content-Type': 'application/json' } : {}),
    },
    body: body ? JSON.stringify(body) : undefined,
  });
});

test('encodes search text and keeps false filters while omitting unset category and history filters', async () => {
  respond(200, '[]');
  await fetchItems(auth, { q: 'salt & pepper', lowOnly: false, categoryId: null });
  expect(fetchMock).toHaveBeenLastCalledWith(
    `${API_URL}/api/inventory/items?businessId=7&q=salt%20%26%20pepper&lowOnly=false`,
    expect.anything(),
  );
  respond(200, '[]');
  await fetchHistory(auth, { page: 0, size: 50 });
  expect(fetchMock).toHaveBeenLastCalledWith(
    `${API_URL}/api/inventory/transactions?businessId=7&page=0&size=50`,
    expect.anything(),
  );
});

test.each([401, 403])('signals an expired session for HTTP %i', async status => {
  respond(status, '');
  await expect(fetchCategories(auth)).rejects.toBeInstanceOf(SessionExpiredError);
});

test.each([
  ['{"errorMessage":"Duplicate name"}', 'Duplicate name'],
  ['{"message":"Invalid name"}', 'Invalid name'],
  ['Service unavailable', 'Something went wrong.'],
])('reports the API error for %s', async (body, message) => {
  respond(400, body);
  await expect(createCategory(auth, 'Baking')).rejects.toThrow(message);
});
