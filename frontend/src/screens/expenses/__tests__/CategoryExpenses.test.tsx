import React from 'react';
import Renderer, { act } from 'react-test-renderer';
import { Button, SelectField, TextField } from '../../../components';
import {
  ExpensesProvider,
  useExpenses,
} from '../../../context/ExpensesContext';
import { AddMaintenanceExpenseScreen } from '../AddMaintenanceExpenseScreen';
import { OtherExpenseForm } from '../OtherExpenseForm';

const mockGoBack = jest.fn();
const mockAddOther = jest.fn((_request: unknown) => Promise.resolve());
jest.mock('../../../services/expenseService', () => ({
  expenseService: { addOther: (request: unknown) => mockAddOther(request) },
}));
jest.mock('../../../navigation/routes', () => ({
  useAppNavigation: () => ({ goBack: mockGoBack }),
}));
// These tests exercise form validation and shared expense state. Avoid loading
// native inputs, modals, and navigation through the components barrel: their
// first-render work can exhaust the per-test timeout on a cold CI worker.
jest.mock('../../../components', () => ({
  Screen: ({ children }: { children: React.ReactNode }) => children,
  TextField: () => null,
  SelectField: () => null,
  Button: () => null,
}));

let state: ReturnType<typeof useExpenses>;
function ObserveExpenses() {
  state = useExpenses();
  return null;
}
let tree: Renderer.ReactTestRenderer;
async function renderForm(form: React.ReactNode) {
  await act(async () => {
    tree = Renderer.create(
      <ExpensesProvider>
        {form}
        <ObserveExpenses />
      </ExpensesProvider>,
    );
  });
}
async function fill(label: string, value: string) {
  await act(async () => {
    tree.root
      .findAllByType(TextField)
      .find(field => field.props.label === label)!
      .props.onChangeText(value);
  });
}
async function press(title: string) {
  await act(async () => {
    tree.root
      .findAllByType(Button)
      .find(button => button.props.title === title)!
      .props.onPress();
  });
}
afterEach(async () => {
  await act(async () => tree.unmount());
  jest.clearAllMocks();
});

test('maintenance rejects invalid inputs and saves equipment, repair date, and amount', async () => {
  await renderForm(<AddMaintenanceExpenseScreen />);
  const count = state.expenses.length;
  await fill('Description', 'Fridge inspection');
  await fill('Repair date', '31/02/2026');
  await fill('Amount', '0');
  await press('Save');
  expect(state.expenses).toHaveLength(count);
  expect(mockGoBack).not.toHaveBeenCalled();
  expect(
    tree.root
      .findAllByType(TextField)
      .find(field => field.props.label === 'Repair date')!.props.error,
  ).toBeDefined();
  await act(async () =>
    tree.root.findByType(SelectField).props.onChange('fridge'),
  );
  await fill('Repair date', '15/09/2026');
  await fill('Amount', '80.25');
  await press('Save');
  expect(state.expenses.at(-1)).toMatchObject({
    category: 'Maintenance',
    equipmentId: 'fridge',
    repairDate: '15/09/2026',
    month: '2026-09',
    description: 'Fridge inspection',
    amount: 80.25,
  });
  expect(mockGoBack).toHaveBeenCalledTimes(1);
});

test('Others validates date and amount, saves entered category, and resets the form', async () => {
  const onAdded = jest.fn();
  await renderForm(<OtherExpenseForm onAdded={onAdded} />);
  await press('Add');
  expect(mockAddOther).not.toHaveBeenCalled();
  await fill('Category', '  Cleaning ');
  await fill('Description', ' Floor cleaner ');
  await fill('Amount', '35.50');
  await fill('Date', '16/10/2026');
  await press('Add');
  expect(mockAddOther).toHaveBeenCalledWith({
    name: 'Cleaning',
    description: 'Floor cleaner',
    amount: 35.5,
    expenseDate: '2026-10-16',
  });
  expect(onAdded).toHaveBeenCalledTimes(1);
  expect(
    tree.root.findAllByType(TextField).every(field => field.props.value === ''),
  ).toBe(true);
});
