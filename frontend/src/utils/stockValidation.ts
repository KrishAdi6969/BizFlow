import { validatePurchaseDate } from './expenseValidation';

/** Today as DD/MM/YYYY, the format the stock forms use for dates. */
export function todayDisplayDate(): string {
  const now = new Date();
  const dd = String(now.getDate()).padStart(2, '0');
  const mm = String(now.getMonth() + 1).padStart(2, '0');
  return `${dd}/${mm}/${now.getFullYear()}`;
}

/** DD/MM/YYYY -> YYYY-MM-DD for the API. Assumes the value already passed validation. */
export function toIsoDate(value: string): string {
  const [dd, mm, yyyy] = value.split('/');
  return `${yyyy}-${mm}-${dd}`;
}

/** A real DD/MM/YYYY date that is today or earlier. */
export function validateStockDate(value: string): string | undefined {
  const formatError = validatePurchaseDate(value);
  if (formatError) {
    return formatError;
  }
  return toIsoDate(value) > toIsoDate(todayDisplayDate())
    ? 'Date cannot be in the future.'
    : undefined;
}

/** Greater than zero, up to 3 decimal places (matches the backend's DECIMAL(12,3)). */
export function validateStockQuantity(value: string): string | undefined {
  return /^\d{1,9}(\.\d{1,3})?$/.test(value.trim()) && Number(value) > 0
    ? undefined
    : 'Enter a quantity greater than 0 with up to 3 decimal places.';
}

/** 0 or more, up to 3 decimal places; used for physical counts, where 0 is a valid result. */
export function validateCountedQuantity(value: string): string | undefined {
  return /^\d{1,9}(\.\d{1,3})?$/.test(value.trim())
    ? undefined
    : 'Enter a quantity of 0 or more with up to 3 decimal places.';
}

/** 0 or more, up to 2 decimal places. */
export function validateCostPerUnit(value: string): string | undefined {
  return /^\d{1,13}(\.\d{1,2})?$/.test(value.trim())
    ? undefined
    : 'Enter an amount of 0 or more with up to 2 decimal places.';
}
