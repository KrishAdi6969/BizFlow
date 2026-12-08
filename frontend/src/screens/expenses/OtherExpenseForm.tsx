import { useState } from 'react';
import { Banner, Button, TextField } from '../../components';
import { useForm } from '../../hooks/useForm';
import { expenseService } from '../../services/expenseService';
import {
  validatePurchaseDate,
  validateUnitCost,
} from '../../utils/expenseValidation';

export function OtherExpenseForm({ onAdded }: { onAdded?: () => void }) {
  const [version, setVersion] = useState(0);
  return (
    <Form
      key={version}
      onSaved={() => {
        setVersion(current => current + 1);
        onAdded?.();
      }}
    />
  );
}

function Form({ onSaved }: { onSaved: () => void }) {
  const { field, handleSubmit, submitError, submitting } = useForm(
    { category: '', description: '', amount: '', date: '' },
    values => ({
      category: values.category.trim() ? undefined : 'Enter a category.',
      description: values.description.trim()
        ? undefined
        : 'Enter a description.',
      amount: validateUnitCost(values.amount),
      date: validatePurchaseDate(values.date),
    }),
  );
  return (
    <>
      <TextField
        label="Category"
        placeholder="e.g. Utilities"
        {...field('category')}
      />
      <TextField
        label="Description"
        placeholder="e.g. Monthly internet bill"
        {...field('description')}
      />
      <TextField
        label="Amount"
        placeholder="0.00"
        keyboardType="decimal-pad"
        {...field('amount')}
      />
      <TextField
        label="Date"
        placeholder="DD/MM/YYYY"
        maxLength={10}
        keyboardType="numbers-and-punctuation"
        {...field('date')}
      />
      {submitError && <Banner message={submitError} variant="error" />}
      <Button
        title="Add"
        loading={submitting}
        onPress={handleSubmit(async values => {
          const [day, month, year] = values.date.split('/');
          const category = values.category.trim();
          const description = values.description.trim();
          const amount = Math.round(Number(values.amount) * 100) / 100;
          await expenseService.addOther({
            name: category,
            description,
            amount,
            expenseDate: `${year}-${month}-${day}`,
          });
          onSaved();
        })}
      />
    </>
  );
}
