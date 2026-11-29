import AsyncStorage from '@react-native-async-storage/async-storage';
import { forecastService } from '../forecastService';
import { API_BASE_URL } from '../authService';

const originalFetch = globalThis.fetch;
const mockFetch = jest.fn();

const flour = {
  itemId: 1,
  name: 'Flour',
  sku: '1',
  unit: 'kg',
  onHand: 10,
  minLevel: 5,
  dailyUsage: 3.4,
  daysLeft: 2.9,
  depletionDate: '2026-12-01',
  status: 'RUNS_OUT_SOON',
  atRisk: true,
  suggestedReorder: 43,
  historyDays: 30,
  removals: 6,
};

const forecast = { asOf: '2026-11-29', horizonDays: 14, lookbackDays: 90, atRiskCount: 1, items: [flour] };

function respond(body: unknown, status = 200) {
  mockFetch.mockResolvedValueOnce({ ok: status < 300, status, text: async () => JSON.stringify(body) });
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

test('requests the forecast for the warning period with the JWT and business headers', async () => {
  respond(forecast);

  await expect(forecastService.forecast(14)).resolves.toEqual(forecast);
  expect(mockFetch).toHaveBeenCalledWith(
    `${API_BASE_URL}/api/v1/analysis/forecast?horizonDays=14`,
    expect.objectContaining({
      headers: expect.objectContaining({ Authorization: 'Bearer token', BUSINESS_ID: '7' }),
    }),
  );
});

test('converts decimal strings and keeps nulls for items with insufficient data', async () => {
  respond({
    ...forecast,
    items: [
      { ...flour, onHand: '10.000', dailyUsage: '3.40', daysLeft: '2.9', suggestedReorder: '43' },
      {
        ...flour,
        itemId: 2,
        name: 'Salt',
        status: 'INSUFFICIENT_DATA',
        atRisk: false,
        dailyUsage: null,
        daysLeft: null,
        depletionDate: null,
        suggestedReorder: null,
      },
    ],
  });

  const result = await forecastService.forecast(14);

  expect(result.items[0]).toEqual(expect.objectContaining({ onHand: 10, dailyUsage: 3.4, suggestedReorder: 43 }));
  expect(result.items[1]).toEqual(
    expect.objectContaining({ status: 'INSUFFICIENT_DATA', dailyUsage: null, depletionDate: null }),
  );
});

test('rejects an unknown status', async () => {
  respond({ ...forecast, items: [{ ...flour, status: 'MAYBE' }] });

  await expect(forecastService.forecast(14)).rejects.toThrow('Invalid forecast API response');
});
