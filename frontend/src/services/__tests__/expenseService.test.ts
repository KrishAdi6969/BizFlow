import AsyncStorage from '@react-native-async-storage/async-storage';
import { expenseService } from '../expenseService';
import { API_BASE_URL } from '../authService';
const originalFetch = globalThis.fetch;
const mockFetch = jest.fn();
const inventory = {
  id: 1,
  category: 'INVENTORY',
  name: 'Flour',
  quantity: '20',
  unitCost: '2.50',
  amount: '50.00',
  month: '2026-10',
  expenseDate: '2026-10-16',
};
function respond(data: unknown, status = 200) {
  mockFetch.mockResolvedValueOnce({
    ok: status < 300,
    status,
    text: async () => JSON.stringify(data),
  });
}
beforeEach(async () => {
  mockFetch.mockReset();
  globalThis.fetch = mockFetch;
  await AsyncStorage.setItem('@bizflow_token', 'token');
  await AsyncStorage.setItem('@bizflow_business_id', '7');
});
afterEach(() => {
  globalThis.fetch = originalFetch;
});

const expenseDate = '2026-10-16';
test.each([
  { category: 'Inventory', expenseDate, unitCost: 2.6 },
  {
    category: 'Maintenance',
    expenseDate,
    amount: 50,
    description: 'Replaced belt',
  },
  { category: 'Others', expenseDate, amount: 25 },
] as const)('updates $category with its editable fields', update => {
  const { category, ...body } = update;
  respond(undefined, 204);
  return expenseService.update('1', update).then(() => {
    expect(mockFetch).toHaveBeenCalledWith(
      `${API_BASE_URL}/api/v1/expenses/${category.toUpperCase()}/1`,
      expect.objectContaining({
        method: 'PUT',
        body: JSON.stringify(body),
      }),
    );
  });
});

test('lists inventory with category/month and existing authentication headers', async () => {
  respond([inventory]);
  await expect(expenseService.list('Inventory', '2026-10')).resolves.toEqual([
    expect.objectContaining({
      category: 'Inventory',
      amount: 50,
      description: 'Flour   20 x 2.50',
      purchaseDate: '16/10/2026',
    }),
  ]);
  expect(mockFetch).toHaveBeenCalledWith(
    `${API_BASE_URL}/api/v1/expenses?category=INVENTORY&month=2026-10`,
    expect.objectContaining({
      headers: expect.objectContaining({
        Authorization: 'Bearer token',
        BUSINESS_ID: '7',
      }),
    }),
  );
});
test('maintenance category maps repair date and server description without a month filter', async () => {
  respond([
    {
      ...inventory,
      category: 'MAINTENANCE',
      equipmentId: 9,
      description: 'Repair',
    },
  ]);
  await expect(expenseService.list('Maintenance')).resolves.toEqual([
    expect.objectContaining({
      category: 'Maintenance',
      equipmentId: '9',
      repairDate: '16/10/2026',
      description: 'Repair',
    }),
  ]);
  expect(mockFetch.mock.calls[0][0]).toBe(
    `${API_BASE_URL}/api/v1/expenses?category=MAINTENANCE`,
  );
});
test('fetches inventory and equipment dropdowns', async () => {
  respond([{ id: 3, name: 'Flour', quantity: '12.5' }]);
  await expect(expenseService.inventoryOptions()).resolves.toEqual([
    { id: 3, name: 'Flour', quantity: 12.5 },
  ]);
  respond([
    { id: 4, name: 'Oven', lastRepairDate: null },
    { id: 5, name: 'Fridge', lastRepairDate: '2026-11-15' },
  ]);
  // The latest repair date from the Analysis page arrives in DD/MM/YYYY
  await expect(expenseService.equipmentOptions()).resolves.toEqual([
    { id: 4, name: 'Oven' },
    { id: 5, name: 'Fridge', lastRepairDate: '15/11/2026' },
  ]);
});
test('creates inventory with server-computed total', async () => {
  respond(inventory, 201);
  const body = {
    inventoryItemId: 3,
    unitCost: 2.5,
    purchaseDate: '2026-10-16',
  };
  await expect(expenseService.createInventory(body)).resolves.toMatchObject({
    amount: 50,
  });
  expect(mockFetch).toHaveBeenCalledWith(
    `${API_BASE_URL}/api/v1/expenses/inventory`,
    expect.objectContaining({ method: 'POST', body: JSON.stringify(body) }),
  );
});
test('creates maintenance with the backend request contract', async () => {
  respond(
    {
      ...inventory,
      category: 'MAINTENANCE',
      equipmentId: 4,
      description: 'Repair',
    },
    201,
  );
  // No repair date: the backend uses the equipment's latest repair date
  const body = {
    equipmentId: 4,
    amount: 80,
    description: 'Repair',
  };
  await expenseService.createMaintenance(body);
  expect(mockFetch).toHaveBeenCalledWith(
    `${API_BASE_URL}/api/v1/expenses/maintenance`,
    expect.objectContaining({ method: 'POST', body: JSON.stringify(body) }),
  );
});
test('displays backend validation errors and rejects network failures', async () => {
  respond({ errorMessage: 'Equipment was not found.' }, 404);
  await expect(expenseService.equipmentOptions()).rejects.toThrow(
    'Equipment was not found.',
  );
  mockFetch.mockRejectedValueOnce(new TypeError('Failed to fetch'));
  await expect(expenseService.inventoryOptions()).rejects.toThrow(
    'Cannot reach the server',
  );
});

test('lists Others for the selected month only', async () => {
  const respondJson = () =>
    mockFetch.mockResolvedValueOnce({
      ok: true,
      status: 200,
      json: async () => [],
      text: async () => '[]',
    });
  respondJson();
  await expenseService.getOthers('2025-12');
  expect(mockFetch).toHaveBeenLastCalledWith(
    `${API_BASE_URL}/api/v1/expenses/others?month=2025-12`,
    expect.anything(),
  );
  respondJson();
  await expenseService.getOthers();
  expect(mockFetch).toHaveBeenLastCalledWith(
    `${API_BASE_URL}/api/v1/expenses/others`,
    expect.anything(),
  );
});

test('loads the months that have expenses', async () => {
  respond(['2026-11', '2025-12']);
  await expect(expenseService.months()).resolves.toEqual([
    '2026-11',
    '2025-12',
  ]);
  expect(mockFetch).toHaveBeenCalledWith(
    `${API_BASE_URL}/api/v1/expenses/months`,
    expect.anything(),
  );
});
