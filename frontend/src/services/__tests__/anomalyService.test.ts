import AsyncStorage from '@react-native-async-storage/async-storage';
import { anomalyService } from '../anomalyService';
import { API_BASE_URL } from '../authService';

const originalFetch = globalThis.fetch;
const mockFetch = jest.fn();

const anomaly = {
  transactionId: 42,
  itemId: 1,
  itemName: 'Flour',
  unit: 'kg',
  supplier: 'Harbour Dry Goods',
  purchaser: 'Sam Lee',
  date: '2026-11-05',
  quantity: 30,
  unitCost: 2,
  amount: 60,
  types: ['HIGH_QUANTITY', 'HIGH_SPEND'],
  reasons: ['Quantity 30 kg is 3× the usual 10 kg.', 'Spend of $60.00 is 3× the usual $20.00.'],
};

const review = {
  id: 5,
  transactionId: 42,
  itemName: 'Flour',
  unit: 'kg',
  supplier: null,
  purchaser: 'Sam Lee',
  purchaseDate: '2026-11-05',
  quantity: 30,
  unitCost: 2,
  amount: 60,
  types: ['HIGH_QUANTITY'],
  reasons: ['Quantity 30 kg is 3× the usual 10 kg.'],
  outcome: 'VALID',
  note: 'Catering order',
  reviewedBy: 'Alex Manager',
  reviewedAt: '2026-11-29T10:15:30Z',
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

test('lists anomalies for a date range with the JWT and business headers', async () => {
  respond({ start: '2026-09-01', end: '2026-11-29', anomalies: [anomaly] });

  await expect(anomalyService.list('2026-09-01', '2026-11-29')).resolves.toEqual({
    start: '2026-09-01',
    end: '2026-11-29',
    anomalies: [anomaly],
  });

  expect(mockFetch).toHaveBeenCalledWith(
    `${API_BASE_URL}/api/v1/analysis/anomalies?start=2026-09-01&end=2026-11-29`,
    expect.objectContaining({
      headers: expect.objectContaining({ Authorization: 'Bearer token', BUSINESS_ID: '7' }),
    }),
  );
});

test('converts decimal strings to numbers', async () => {
  respond({
    start: '2026-09-01',
    end: '2026-11-29',
    anomalies: [{ ...anomaly, quantity: '30.000', unitCost: '2.00', amount: '60.00' }],
  });

  const result = await anomalyService.list('2026-09-01', '2026-11-29');

  expect(result.anomalies[0]).toEqual(
    expect.objectContaining({ quantity: 30, unitCost: 2, amount: 60 }),
  );
});

test('rejects a response with an unknown anomaly type', async () => {
  respond({ start: '2026-09-01', end: '2026-11-29', anomalies: [{ ...anomaly, types: ['WEIRD'] }] });

  await expect(anomalyService.list('2026-09-01', '2026-11-29')).rejects.toThrow(
    'Invalid anomaly API response',
  );
});

test('loads the review history', async () => {
  respond([review]);

  await expect(anomalyService.reviews()).resolves.toEqual([review]);
  expect(mockFetch).toHaveBeenCalledWith(
    `${API_BASE_URL}/api/v1/analysis/anomalies/reviews`,
    expect.anything(),
  );
});

test('marks an anomaly as reviewed with a trimmed note', async () => {
  respond(review, 201);

  await expect(anomalyService.markReviewed(42, 'VALID', '  Catering order ')).resolves.toEqual(review);

  expect(mockFetch).toHaveBeenCalledWith(
    `${API_BASE_URL}/api/v1/analysis/anomalies/42/review`,
    expect.objectContaining({
      method: 'POST',
      body: JSON.stringify({ outcome: 'VALID', note: 'Catering order' }),
    }),
  );
});

test('sends no note when it is blank and surfaces backend errors', async () => {
  respond({ errorMessage: 'This anomaly has already been reviewed.' }, 409);

  await expect(anomalyService.markReviewed(42, 'ERROR', '   ')).rejects.toThrow(
    'This anomaly has already been reviewed.',
  );
  expect(mockFetch).toHaveBeenCalledWith(
    expect.any(String),
    expect.objectContaining({ body: JSON.stringify({ outcome: 'ERROR', note: null }) }),
  );
});
