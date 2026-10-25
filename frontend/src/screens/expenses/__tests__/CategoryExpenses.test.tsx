jest.mock('../../../components/Banner', () => ({
  Banner: require('../../../components').Banner,
}));
jest.mock('../../../components/Button', () => ({
  Button: require('../../../components').Button,
}));
import { ExpensesScreen } from '../ExpensesScreen';
import { expenseService } from '../../../services/expenseService';
import { AddInventoryExpenseScreen } from '../AddInventoryExpenseScreen';
import React from 'react';
import Renderer, { act } from 'react-test-renderer';
import { Banner, Button, SelectField, TextField } from '../../../components';
import {
  ExpensesProvider,
  useExpenses,
} from '../../../context/ExpensesContext';
import { AddMaintenanceExpenseScreen } from '../AddMaintenanceExpenseScreen';
import { OtherExpenseForm } from '../OtherExpenseForm';

jest.mock('../../../context/AuthContext', () => ({
  useAuth: () => ({
    token: 'token',
    businessId: '1',
    user: { role: 'BUSINESS_OWNER' },
  }),
}));
jest.mock('@react-navigation/native', () => ({
  useIsFocused: () => true,
  useRoute: () => ({ params: undefined }),
}));
jest.mock('../../../services/expenseService', () => ({
  apiDate: (date: string) => date.split('/').reverse().join('-'),
  expenseService: {
    inventoryOptions: jest.fn(),
    equipmentOptions: jest.fn(),
    createInventory: jest.fn(),
    createMaintenance: jest.fn(),
    list: jest.fn(),
    getOthers: jest.fn().mockResolvedValue([]),
    addOther: (request: unknown) => mockAddOther(request),
  },
}));
beforeEach(() => {
  jest.mocked(expenseService.list).mockResolvedValue([]);
  jest.mocked(expenseService.equipmentOptions).mockResolvedValue([
    { id: 1, name: 'Oven' },
    { id: 2, name: 'Fridge' },
  ]);
  jest
    .mocked(expenseService.inventoryOptions)
    .mockResolvedValue([{ id: 3, name: 'Flour', quantity: 20 }]);
  jest.mocked(expenseService.createMaintenance).mockResolvedValue({
    id: '5',
    category: 'Maintenance',
    month: '2026-09',
    description: 'Fridge inspection',
    amount: 80.25,
  });
  jest.mocked(expenseService.createInventory).mockResolvedValue({
    id: '6',
    category: 'Inventory',
    month: '2026-10',
    description: 'Flour',
    amount: 50,
  });
});
const mockGoBack = jest.fn();
const mockAddOther = jest.fn((_request: unknown) => Promise.resolve());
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
  Banner: () => null,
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
  await act(async () => tree.root.findByType(SelectField).props.onChange('2'));
  await fill('Repair date', '15/09/2026');
  await fill('Amount', '80.25');
  await press('Save');
  expect(expenseService.createMaintenance).toHaveBeenCalledWith({
    equipmentId: 2,
    repairDate: '2026-09-15',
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

test('inventory uses API quantity and submits only the item, cost, and ISO date', async () => {
  await renderForm(<AddInventoryExpenseScreen />);
  expect(
    tree.root
      .findAllByType(TextField)
      .find(field => field.props.label === 'Quantity')!.props,
  ).toMatchObject({ value: '20 (from inventory)', editable: false });
  await fill('Cost per unit', '2.50');
  await fill('Purchase date', '16/10/2026');
  await press('Save');
  expect(expenseService.createInventory).toHaveBeenCalledWith({
    inventoryItemId: 3,
    unitCost: 2.5,
    purchaseDate: '2026-10-16',
  });
  expect(state.month).toBe('2026-10');
  expect(mockGoBack).toHaveBeenCalledTimes(1);
});

test('failed save keeps values and stays on the maintenance form', async () => {
  jest
    .mocked(expenseService.createMaintenance)
    .mockRejectedValueOnce(new Error('Equipment was not found.'));
  await renderForm(<AddMaintenanceExpenseScreen />);
  await fill('Description', 'Repair');
  await fill('Repair date', '16/10/2026');
  await fill('Amount', '80');
  await press('Save');
  expect(tree.root.findByType(Banner).props.message).toBe(
    'Equipment was not found.',
  );
  expect(mockGoBack).not.toHaveBeenCalled();
  expect(
    tree.root
      .findAllByType(TextField)
      .find(field => field.props.label === 'Description')!.props.value,
  ).toBe('Repair');
});

test('empty dropdown does not expose a save form', async () => {
  jest.mocked(expenseService.inventoryOptions).mockResolvedValueOnce([]);
  await renderForm(<AddInventoryExpenseScreen />);
  expect(tree.root.findAllByType(TextField)).toHaveLength(0);
  expect(expenseService.createInventory).not.toHaveBeenCalled();
});

test('list filters use the category API and retry failures without showing sample inventory', async () => {
  jest.mocked(expenseService.list).mockRejectedValueOnce(new Error('Offline'));
  await renderForm(<ExpensesScreen />);
  expect(tree.root.findByType(Banner).props.message).toBe('Offline');
  await press('Retry');
  expect(expenseService.list).toHaveBeenLastCalledWith(
    'Inventory',
    state.month,
    expect.anything(),
  );
  await act(async () =>
    tree.root
      .findAllByProps({ accessibilityLabel: 'Maintenance' })[0]
      .props.onPress(),
  );
  expect(expenseService.list).toHaveBeenLastCalledWith(
    'Maintenance',
    undefined,
    expect.anything(),
  );
  const calls = jest.mocked(expenseService.list).mock.calls.length;
  await act(async () =>
    tree.root
      .findAllByProps({ accessibilityLabel: 'Others' })[0]
      .props.onPress(),
  );
  expect(expenseService.list).toHaveBeenCalledTimes(calls);
});
