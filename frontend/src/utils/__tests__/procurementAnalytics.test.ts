import {
  breakdownBy,
  formatChange,
  formatCurrency,
  groupSpending,
  inRange,
  parseIsoDate,
  percentChange,
  previousPeriod,
  Purchase,
  sumAmounts,
  toIsoDate,
  validateRange,
} from '../procurementAnalytics';

const d = (s: string) => parseIsoDate(s)!;

const purchases: Purchase[] = [
  { id: 1, date: '2026-10-05', supplier: 'A', category: 'Produce', amount: 50 },
  { id: 2, date: '2026-11-03', supplier: 'A', category: 'Produce', amount: 100 },
  { id: 3, date: '2026-11-04', supplier: 'B', category: 'Dairy', amount: 200 },
  { id: 4, date: '2026-11-17', supplier: 'A', category: 'Dairy', amount: 25.5 },
];

describe('procurementAnalytics', () => {
  it('parses strict ISO dates and rejects impossible ones', () => {
    expect(toIsoDate(d('2026-02-28'))).toBe('2026-02-28');
    expect(parseIsoDate('2026-02-30')).toBeNull();
    expect(parseIsoDate('22/11/2026')).toBeNull();
  });

  it('validates custom ranges', () => {
    const today = d('2026-11-22');
    expect(validateRange('2026-11-01', '2026-11-22', today)).toBeNull();
    expect(validateRange('bad', '2026-11-22', today)).toMatch(/YYYY-MM-DD/);
    expect(validateRange('2026-11-10', '2026-11-01', today)).toMatch(/on or before/);
    expect(validateRange('2026-11-01', '2026-11-30', today)).toMatch(/future/);
  });

  it('computes the previous equivalent period', () => {
    const prev = previousPeriod({ start: d('2026-11-01'), end: d('2026-11-30') });
    expect(toIsoDate(prev.start)).toBe('2026-10-02');
    expect(toIsoDate(prev.end)).toBe('2026-10-31');
  });

  it('totals spending in a range', () => {
    const nov = inRange(purchases, { start: d('2026-11-01'), end: d('2026-11-30') });
    expect(sumAmounts(nov)).toBe(325.5);
  });

  it('groups by day, week and month with zero-filled buckets', () => {
    const range = { start: d('2026-11-02'), end: d('2026-11-08') };
    const days = groupSpending(purchases, range, 'day');
    expect(days).toHaveLength(7);
    expect(days.map(b => b.total)).toEqual([0, 100, 200, 0, 0, 0, 0]);

    const weeks = groupSpending(purchases, { start: d('2026-11-01'), end: d('2026-11-22') }, 'week');
    // Nov 1 is a Sunday, so the first week starts Mon Oct 26.
    expect(weeks[0].key).toBe('2026-10-26');
    expect(weeks.map(b => b.total)).toEqual([0, 300, 0, 25.5]);

    const months = groupSpending(purchases, { start: d('2026-10-01'), end: d('2026-11-30') }, 'month');
    expect(months.map(b => b.total)).toEqual([50, 325.5]);
  });

  it('breaks down by supplier and category with change vs previous', () => {
    const current = inRange(purchases, { start: d('2026-11-01'), end: d('2026-11-30') });
    const previous = inRange(purchases, { start: d('2026-10-01'), end: d('2026-10-31') });

    const suppliers = breakdownBy('supplier', current, previous);
    expect(suppliers.map(s => s.name)).toEqual(['B', 'A']);
    expect(suppliers[1].change).toBeCloseTo(151);
    expect(suppliers[0].change).toBeNull();

    const categories = breakdownBy('category', current, previous);
    expect(categories[0]).toMatchObject({ name: 'Dairy', total: 225.5 });
    expect(categories.reduce((s, c) => s + c.share, 0)).toBeCloseTo(1);
  });

  it('formats currency and change', () => {
    expect(formatCurrency(1234.5)).toBe('$1,234.50');
    expect(formatChange(12.345)).toBe('+12.3%');
    expect(formatChange(-3)).toBe('-3.0%');
    expect(formatChange(null)).toBe('—');
    expect(percentChange(10, 0)).toBeNull();
  });
});
