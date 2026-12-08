import { validatePurchaseDate, validateUnitCost } from '../expenseValidation';

describe('inventory expense validation', () => {
  test.each(['0', '-1', 'abc', 'Infinity', '1.234', ''])(
    'rejects invalid unit cost %s',
    value => {
      expect(validateUnitCost(value)).toBeDefined();
    },
  );
  test.each(['0.01', '2.50', '8'])('accepts positive unit cost %s', value => {
    expect(validateUnitCost(value)).toBeUndefined();
  });
  test.each([
    '31/04/2026',
    '29/02/2026',
    '00/10/2026',
    '12/13/2026',
    '2026-10-16',
    '',
  ])('rejects invalid date %s', value => {
    expect(validatePurchaseDate(value)).toBeDefined();
  });
  test.each(['29/02/2024', '16/10/2026', '31/12/2026'])(
    'accepts real date %s',
    value => {
      expect(validatePurchaseDate(value)).toBeUndefined();
    },
  );
});
