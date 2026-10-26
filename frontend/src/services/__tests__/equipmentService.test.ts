import AsyncStorage from '@react-native-async-storage/async-storage';
import { equipmentService } from '../equipmentService';
import { API_BASE_URL } from '../authService';
const originalFetch = globalThis.fetch;
const mockFetch = jest.fn();
const saved = { id: 1, name: 'Oven', company: 'Acme', cost: '120.00' };
function respond(body: unknown, status = 200) {
  mockFetch.mockResolvedValueOnce({
    ok: status < 300,
    status,
    text: async () => JSON.stringify(body),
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
test('loads backend equipment using existing JWT and business headers', async () => {
  respond([saved]);
  await expect(equipmentService.list()).resolves.toEqual([
    { ...saved, cost: 120 },
  ]);
  expect(mockFetch).toHaveBeenCalledWith(
    `${API_BASE_URL}/api/v1/equipment`,
    expect.objectContaining({
      headers: expect.objectContaining({
        Authorization: 'Bearer token',
        BUSINESS_ID: '7',
      }),
    }),
  );
});
test('posts the equipment contract and returns the persisted ID', async () => {
  respond(saved, 201);
  const body = { name: 'Oven', company: 'Acme', cost: 120 };
  await expect(equipmentService.create(body)).resolves.toEqual({
    id: 1,
    ...body,
  });
  expect(mockFetch).toHaveBeenCalledWith(
    `${API_BASE_URL}/api/v1/equipment`,
    expect.objectContaining({ method: 'POST', body: JSON.stringify(body) }),
  );
});
test('surfaces equipment errors and rejects malformed records', async () => {
  respond({ errorMessage: 'Company is required.' }, 400);
  await expect(
    equipmentService.create({ name: 'Oven', company: '', cost: 120 }),
  ).rejects.toThrow('Company is required.');
  respond([{ ...saved, cost: null }]);
  await expect(equipmentService.list()).rejects.toThrow(
    'Invalid equipment API response',
  );
});
