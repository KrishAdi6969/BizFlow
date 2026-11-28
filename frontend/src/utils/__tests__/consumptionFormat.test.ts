import {
  bucketLabel,
  defaultGrouping,
  formatQuantity,
  formatRate,
  presetRange,
  formatTurnover,
  validateConsumptionRange,
} from '../consumptionFormat';
import { toIsoDate } from '../procurementAnalytics';

const TODAY = new Date(2026, 10, 25); // 25 Nov 2026

describe('formatRate', () => {
  test('shows a whole number per week like the design', () => {
    expect(formatRate(24, 'kg')).toBe('24 kg/wk');
  });
  test('keeps up to two decimals without trailing zeros', () => {
    expect(formatRate(14.25, 'kg')).toBe('14.25 kg/wk');
    expect(formatRate(6.5, 'L')).toBe('6.5 L/wk');
    expect(formatRate(23.333, 'kg')).toBe('23.33 kg/wk');
  });
});

describe('formatQuantity', () => {
  test('adds the unit and groups thousands', () => {
    expect(formatQuantity(28.5, 'kg')).toBe('28.5 kg');
    expect(formatQuantity(1250, 'g')).toBe('1,250 g');
    expect(formatQuantity(0, 'L')).toBe('0 L');
  });
});

describe('bucketLabel', () => {
  const point = { start: '2026-11-02', end: '2026-11-08', quantity: 3 };
  test('labels days and weeks by their first day', () => {
    expect(bucketLabel(point, 'DAY')).toBe('Nov 2');
    expect(bucketLabel(point, 'WEEK')).toBe('Nov 2');
  });
  test('labels months by name', () => {
    expect(bucketLabel({ ...point, start: '2026-10-15' }, 'MONTH')).toBe('Oct');
  });
});

describe('presetRange', () => {
  test('ends today and includes today in the length', () => {
    const range = presetRange('7d', TODAY)!;
    expect(toIsoDate(range.start)).toBe('2026-11-19');
    expect(toIsoDate(range.end)).toBe('2026-11-25');
  });
  test('uses 30, 91, 182 and 365 days for the longer presets', () => {
    expect(toIsoDate(presetRange('30d', TODAY)!.start)).toBe('2026-10-27');
    expect(toIsoDate(presetRange('3m', TODAY)!.start)).toBe('2026-08-27');
    expect(toIsoDate(presetRange('6m', TODAY)!.start)).toBe('2026-05-28');
    expect(toIsoDate(presetRange('12m', TODAY)!.start)).toBe('2025-11-26');
  });
  test('returns null for a custom period', () => {
    expect(presetRange('custom', TODAY)).toBeNull();
  });
});

describe('defaultGrouping', () => {
  const days = (n: number) => ({ start: new Date(2026, 0, 1), end: new Date(2026, 0, n) });
  test('uses days up to a month, weeks up to about 3 months, then months', () => {
    expect(defaultGrouping(days(31))).toBe('DAY');
    expect(defaultGrouping(days(32))).toBe('WEEK');
    expect(defaultGrouping(days(92))).toBe('WEEK');
    expect(defaultGrouping(days(93))).toBe('MONTH');
  });
});

describe('validateConsumptionRange', () => {
  test('accepts a valid range', () => {
    expect(validateConsumptionRange('2026-11-01', '2026-11-25', TODAY)).toBeNull();
  });
  test('reuses the Spending screen messages', () => {
    expect(validateConsumptionRange('11/01/2026', '2026-11-25', TODAY)).toBe('Enter dates as YYYY-MM-DD.');
    expect(validateConsumptionRange('2026-11-10', '2026-11-01', TODAY)).toBe(
      'Start date must be on or before the end date.',
    );
    expect(validateConsumptionRange('2026-11-01', '2026-11-26', TODAY)).toBe(
      'End date cannot be in the future.',
    );
  });
  test('rejects ranges longer than 366 days', () => {
    expect(validateConsumptionRange('2025-11-24', '2026-11-25', TODAY)).toBe(
      'Choose a range of 366 days or less.',
    );
    expect(validateConsumptionRange('2025-11-25', '2026-11-25', TODAY)).toBeNull();
  });
});

describe('formatTurnover', () => {
  test('shows one decimal and a times sign', () => {
    expect(formatTurnover(2.04)).toBe('2.0×');
    expect(formatTurnover(0.25)).toBe('0.3×');
  });
  test('shows a dash when there was no stock on hand', () => {
    expect(formatTurnover(null)).toBe('—');
  });
});
