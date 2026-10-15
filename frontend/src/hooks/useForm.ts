import { useState } from 'react';
import { useSubmit } from './useSubmit';

type FormValues = Record<string, string>;
type FormErrors<T> = Partial<Record<keyof T, string>>;

/**
 * Lightweight, type-safe form management hook for BizFlow screens.
 *
 * Designed to reduce repetitive state boilerplate across all form screens:
 * - Auth (Login, Sign-up, Reset Password, New Password)
 * - Inventory (Add Item, Edit Item, Receive Stock, Stock Out, Adjust Stock)
 * - Expenses (Enter Expense, Edit Expense, Record Date)
 * - Audits (Manual Report Entry)
 *
 * Features:
 * 1. Automatic field prop generation via `field(key)`: returns `{ value, error, onChangeText }`
 *    which spreads directly onto `<TextField {...field('sku')} />`.
 * 2. Pre-submit validation: runs the validator function and stops submission if any field fails.
 * 3. Integrated submission state: provides `submitting` (for button loaders) and `submitError` (for Banner alerts).
 *
 * Example usage in an Inventory form:
 * ```tsx
 * const { field, handleSubmit, submitError, submitting } = useForm(
 *   { name: '', sku: '', quantity: '0' },
 *   values => ({
 *     name: validateRequired(values.name, 'Name'),
 *     sku: validateRequired(values.sku, 'SKU'),
 *     quantity: Number(values.quantity) <= 0 ? 'Quantity must be > 0' : undefined,
 *   }),
 * );
 *
 * return (
 *   <Screen title="Add Item">
 *     <TextField label="Item Name" {...field('name')} />
 *     <TextField label="SKU" {...field('sku')} />
 *     <TextField label="Quantity" keyboardType="numeric" {...field('quantity')} />
 *     {submitError && <Banner message={submitError} variant="error" />}
 *     <Button title="Save" onPress={handleSubmit(async (v) => api.save(v))} loading={submitting} />
 *   </Screen>
 * );
 * ```
 */
export function useForm<T extends FormValues>(
  initialValues: T,
  validate: (values: T) => FormErrors<T>,
) {
  const [values, setValues] = useState(initialValues);
  const [errors, setErrors] = useState<FormErrors<T>>({});
  const { error: submitError, submitting, run } = useSubmit();

  const field = (name: keyof T) => ({
    value: values[name],
    error: errors[name],
    onChangeText: (text: string) =>
      setValues(current => ({ ...current, [name]: text })),
  });

  const handleSubmit = (onValid: (values: T) => Promise<void>) => () => {
    const validationErrors = validate(values);
    setErrors(validationErrors);
    if (!Object.values(validationErrors).some(Boolean)) {
      run(() => onValid(values));
    }
  };

  return { field, handleSubmit, submitError, submitting };
}
