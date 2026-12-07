import { requestJson } from '../apiClient';
import { procurementService } from '../procurementService';

jest.mock('../apiClient', () => ({ requestJson: jest.fn() }));
const request = jest.mocked(requestJson);
const params = { start: '2026-10-01', end: '2026-10-30', groupBy: 'week' as const };
const breakdown = { name: 'Baking', total: '10.50', previousTotal: '0', share: '1' };
const payload = {
  ...params, previousStart: '2026-09-01', previousEnd: '2026-09-30',
  total: '10.50', previousTotal: '0', changePercent: null, purchaseCount: '1',
  series: [{ periodStart: '2026-10-01', total: '10.50' }],
  suppliers: [breakdown], categories: [{ ...breakdown, changePercent: '12.5' }],
};

test('parses numeric API values, preserves missing comparisons, and forwards the abort signal', async () => {
  const { signal } = new AbortController();
  request.mockResolvedValueOnce(payload);
  await expect(procurementService.spending(params, signal)).resolves.toMatchObject({
    total: 10.5, previousTotal: 0, changePercent: null, purchaseCount: 1,
    series: [{ periodStart: '2026-10-01', total: 10.5 }],
    suppliers: [{ name: 'Baking', share: 1, changePercent: null }],
    categories: [{ changePercent: 12.5 }],
  });
  expect(request).toHaveBeenCalledWith(
    '/api/v1/analysis/procurement?start=2026-10-01&end=2026-10-30&groupBy=WEEK',
    { signal },
  );
});

test.each([
  null, 'invalid', { ...payload, start: 123 }, { ...payload, total: null },
  { ...payload, total: '' }, { ...payload, total: 'invalid' },
  { ...payload, suppliers: {} }, { ...payload, series: [null] },
  { ...payload, categories: [{ ...breakdown, name: 12 }] },
])('rejects malformed spending data', async body => {
  request.mockResolvedValueOnce(body);
  await expect(procurementService.spending(params)).rejects.toThrow('Invalid procurement API response');
});
