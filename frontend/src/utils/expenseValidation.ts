/** Accept only a real calendar date in DD/MM/YYYY format. */
export function validatePurchaseDate(value: string): string | undefined {
  const match = /^(\d{2})\/(\d{2})\/(\d{4})$/.exec(value);
  if (match) {
    const [, day, month, year] = match.map(Number);
    const date = new Date(year, month - 1, day);
    if (
      year >= 1900 &&
      date.getFullYear() === year &&
      date.getMonth() === month - 1 &&
      date.getDate() === day
    ) {
      return undefined;
    }
  }
  return 'Enter a valid date in DD/MM/YYYY format.';
}

export function validateUnitCost(value: string): string | undefined {
  return /^\d+(\.\d{1,2})?$/.test(value) &&
    Number.isFinite(Number(value)) &&
    Number(value) > 0 &&
    Number(value) <= Number.MAX_SAFE_INTEGER / 100 / 20
    ? undefined
    : 'Enter an amount greater than 0 with up to two decimal places.';
}
