import React from 'react';
import Renderer, { act } from 'react-test-renderer';
import { Button, TextField } from '../../../components';
import { expenseService } from '../../../services/expenseService';
import { EditExpenseScreen } from '../EditExpenseScreen';

jest.mock('@react-navigation/native', () => ({
  useRoute: () => ({
    params: {
      id: '5',
      category: 'Maintenance',
      name: 'Oven',
      amount: 80,
      description: 'Replaced belt',
      date: '15/11/2026',
    },
  }),
}));
jest.mock('../../../context/ExpensesContext', () => ({
  useExpenses: () => ({ setMonth: jest.fn() }),
}));
jest.mock('../../../navigation/routes', () => ({
  useAppNavigation: () => ({ goBack: jest.fn(), isFocused: () => true }),
}));
jest.mock('../../../components', () => ({
  Screen: ({ children }: { children: React.ReactNode }) => children,
  TextField: () => null,
  Button: () => null,
  Banner: () => null,
}));
jest.mock('../../../services/expenseService', () => ({
  apiDate: (date: string) => date.split('/').reverse().join('-'),
  expenseService: { update: jest.fn().mockResolvedValue(undefined) },
}));

test('the repair date of a maintenance expense is shown but not editable', async () => {
  let tree!: Renderer.ReactTestRenderer;
  await act(async () => {
    tree = Renderer.create(<EditExpenseScreen />);
  });
  const date = tree.root
    .findAllByType(TextField)
    .find(field => field.props.label === 'Repair date')!;
  expect(date.props).toMatchObject({ value: '15/11/2026', editable: false });

  await act(async () =>
    tree.root
      .findAllByType(Button)
      .find(button => button.props.title === 'Save changes')!
      .props.onPress(),
  );
  expect(expenseService.update).toHaveBeenCalledWith(
    '5',
    expect.objectContaining({ category: 'Maintenance', expenseDate: '2026-11-15' }),
  );
});
