import { useState } from 'react';
import { Button, SelectField, TextField } from '../../components';
import {
  otherExpenseCategories,
  useExpenses,
} from '../../context/ExpensesContext';
import { useForm } from '../../hooks/useForm';
import {
  validatePurchaseDate,
  validateUnitCost,
} from '../../utils/expenseValidation';

export function OtherExpenseForm() {
  const [version, setVersion] = useState(0);
  return (
    <Form key={version} onSaved={() => setVersion(current => current + 1)} />
  );
}

function Form({ onSaved }: { onSaved: () => void }) {
  const [category, setCategory] = useState(otherExpenseCategories[0]);
  const { addExpense } = useExpenses();
  const { field, handleSubmit, submitting } = useForm(
    { amount: '', date: '' },
    values => ({
      amount: validateUnitCost(values.amount),
      date: validatePurchaseDate(values.date),
    }),
  );
  return (
    <>
      <SelectField
        label="Category"
        value={category}
        options={otherExpenseCategories.map(value => ({ label: value, value }))}
        onChange={setCategory}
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
      <Button
        title="Add"
        loading={submitting}
        onPress={handleSubmit(async values => {
          const [, month, year] = values.date.split('/');
          addExpense({
            category: 'Others',
            expenseCategory: category,
            description: category,
            month: `${year}-${month}`,
            purchaseDate: values.date,
            amount: Math.round(Number(values.amount) * 100) / 100,
          });
          onSaved();
        })}
      />
    </>
  );
}
