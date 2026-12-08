import {
  todayDisplayDate, toIsoDate, validateCostPerUnit, validateItemCount,
  validateSku, validateStockDate, validateStockQuantity,
} from '../stockValidation';

test('formats stock dates and rejects impossible and future dates', () => {
  jest.useFakeTimers({ now: new Date(2026, 10, 3, 12) });
  try {
    expect(todayDisplayDate()).toBe('03/11/2026');
    expect(toIsoDate('03/11/2026')).toBe('2026-11-03');
    expect(validateStockDate('03/11/2026')).toBeUndefined();
    expect(validateStockDate('04/11/2026')).toBe('Date cannot be in the future.');
    expect(validateStockDate('31/11/2026')).toBe('Enter a valid date in DD/MM/YYYY format.');
  } finally {
    jest.useRealTimers();
  }
});

test('distinguishes positive transaction quantities from nonnegative stock counts', () => {
  expect(validateStockQuantity(' 1 ')).toBeUndefined();
  expect(validateStockQuantity('0')).toBeDefined();
  expect(validateStockQuantity('1.5')).toBeDefined();
  expect(validateItemCount('0')).toBeUndefined();
  expect(validateItemCount('-1')).toBeDefined();
  expect(validateItemCount('1000000000')).toBeDefined();
});

test('enforces different precision limits for pack size and unit cost', () => {
  expect(validateSku('0.125')).toBeUndefined();
  expect(validateSku('0')).toBeDefined();
  expect(validateSku('0.0001')).toBeDefined();
  expect(validateCostPerUnit('0')).toBeUndefined();
  expect(validateCostPerUnit('1.25')).toBeUndefined();
  expect(validateCostPerUnit('1.125')).toBeDefined();
});
