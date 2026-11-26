import AsyncStorage from '@react-native-async-storage/async-storage';
import { analysisService } from '../analysisService';
import { API_BASE_URL } from '../authService';

const originalFetch = globalThis.fetch;
const mockFetch = jest.fn();

const report = {
  from: '2026-11-01',
  to: '2026-11-14',
  previousFrom: '2026-10-18',
  previousTo: '2026-10-31',
  groupBy: 'WEEK',
  items: [
    {
      itemId: 42,
      name: 'Flour',
      unit: 'kg',
      total: 28,
      perWeek: 14.0,
      previousTotal: 20,
      changePercent: 40.0,
      value: 56.0,
      top: true,
    },
    {
      itemId: 7,
      name: 'Salt',
      unit: 'kg',
      total: 0,
      perWeek: 0,
      previousTotal: 0,
      changePercent: null,
      value: null,
      top: false,
    },
  ],
  series: [{ start: '2026-11-01', end: '2026-11-01', quantity: 4 }],
};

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

test('requests consumption for a date range with the JWT and business headers', async () => {
  respond(report);

  await expect(
    analysisService.consumption({ from: '2026-11-01', to: '2026-11-14' }),
  ).resolves.toEqual(report);

  expect(mockFetch).toHaveBeenCalledWith(
    `${API_BASE_URL}/api/v1/analysis/consumption?from=2026-11-01&to=2026-11-14`,
    expect.objectContaining({
      headers: expect.objectContaining({
        Authorization: 'Bearer token',
        BUSINESS_ID: '7',
      }),
    }),
  );
});

test('sends the item and grouping when given', async () => {
  respond(report);

  await analysisService.consumption({
    from: '2026-11-01',
    to: '2026-11-14',
    itemId: 42,
    groupBy: 'DAY',
  });

  expect(mockFetch).toHaveBeenCalledWith(
    `${API_BASE_URL}/api/v1/analysis/consumption?from=2026-11-01&to=2026-11-14&itemId=42&groupBy=DAY`,
    expect.anything(),
  );
});

test('converts decimal strings to numbers', async () => {
  respond({
    ...report,
    items: [{ ...report.items[0], total: '28.500', perWeek: '14.25', value: '57.00' }],
    series: [{ start: '2026-11-01', end: '2026-11-01', quantity: '4.5' }],
  });

  const result = await analysisService.consumption({ from: '2026-11-01', to: '2026-11-14' });

  expect(result.items[0]).toEqual(
    expect.objectContaining({ total: 28.5, perWeek: 14.25, value: 57 }),
  );
  expect(result.series[0].quantity).toBe(4.5);
});

test('surfaces server errors', async () => {
  respond({ errorMessage: 'The end date cannot be in the future.' }, 400);

  await expect(
    analysisService.consumption({ from: '2026-11-01', to: '2030-01-01' }),
  ).rejects.toThrow('The end date cannot be in the future.');
});

test('rejects a malformed response', async () => {
  respond({ ...report, items: [{ itemId: 42 }] });

  await expect(
    analysisService.consumption({ from: '2026-11-01', to: '2026-11-14' }),
  ).rejects.toThrow('Invalid consumption API response');
});
