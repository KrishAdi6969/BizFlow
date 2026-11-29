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
import { ScrollView, StyleSheet, View } from 'react-native';
import Renderer, { act } from 'react-test-renderer';
import { Banner, Button, Screen, SelectField, TextField } from '../../../components';
import {
  ExpensesProvider,
  useExpenses,
} from '../../../context/ExpensesContext';
import * as ResponsiveModule from '../../../hooks/useResponsive';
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
    months: jest.fn(),
    getOthers: jest.fn(),
    addOther: (request: unknown) => mockAddOther(request),
  },
}));
beforeEach(() => {
  jest.mocked(expenseService.list).mockResolvedValue([]);
  jest.mocked(expenseService.months).mockResolvedValue([]);
  jest.mocked(expenseService.getOthers).mockResolvedValue([]);
  jest.mocked(expenseService.equipmentOptions).mockResolvedValue([
    { id: 1, name: 'Oven', lastRepairDate: '01/09/2026' },
    { id: 2, name: 'Fridge', lastRepairDate: '15/09/2026' },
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

function repairDateField() {
  return tree.root
    .findAllByType(TextField)
    .find(field => field.props.label === 'Latest repair date')!;
}

test('maintenance shows the equipment repair date read-only and saves equipment and amount', async () => {
  await renderForm(<AddMaintenanceExpenseScreen />);
  // Automatically shows the selected equipment's date from the Analysis page
  expect(repairDateField().props).toMatchObject({
    value: '01/09/2026',
    editable: false,
  });
  expect(repairDateField().props.onChangeText).toBeUndefined();

  await fill('Description', 'Fridge inspection');
  await fill('Amount', '0');
  await press('Save');
  expect(expenseService.createMaintenance).not.toHaveBeenCalled();
  expect(mockGoBack).not.toHaveBeenCalled();

  await act(async () => tree.root.findByType(SelectField).props.onChange('2'));
  expect(repairDateField().props.value).toBe('15/09/2026');
  await fill('Amount', '80.25');
  await press('Save');
  expect(expenseService.createMaintenance).toHaveBeenCalledWith({
    equipmentId: 2,
    description: 'Fridge inspection',
    amount: 80.25,
  });
  expect(mockGoBack).toHaveBeenCalledTimes(1);
});

test('maintenance cannot be saved until a repair date is recorded on the Analysis page', async () => {
  jest
    .mocked(expenseService.equipmentOptions)
    .mockResolvedValueOnce([{ id: 1, name: 'Oven' }]);
  await renderForm(<AddMaintenanceExpenseScreen />);
  expect(repairDateField().props).toMatchObject({
    value: 'Not recorded',
    editable: false,
  });
  expect(
    tree.root
      .findAllByType(Button)
      .find(button => button.props.title === 'Save')!.props.disabled,
  ).toBe(true);
  await fill('Description', 'Inspection');
  await fill('Amount', '10');
  await press('Save');
  expect(expenseService.createMaintenance).not.toHaveBeenCalled();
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
    state.month,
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

test('selecting a month from the drop-down shows only that month on every tab', async () => {
  jest.mocked(expenseService.months).mockResolvedValue(['2026-10', '2025-12']);
  jest.mocked(expenseService.getOthers).mockResolvedValue([
    {
      id: 9,
      category: 'OTHERS',
      name: 'Utilities',
      description: 'December power bill',
      amount: 120,
      expenseDate: '2025-12-20',
      userId: 1,
    },
  ]);
  await renderForm(<ExpensesScreen />);

  const options = tree.root.findByType(SelectField).props.options as {
    value: string;
    label: string;
  }[];
  // Months that have expenses, across years, newest first, plus the current month
  expect(options.map(option => option.value)).toEqual(
    expect.arrayContaining(['2026-10', '2025-12', state.month]),
  );
  expect(options.map(option => option.value)).toEqual(
    [...options.map(option => option.value)].sort().reverse(),
  );
  expect(options.find(option => option.value === '2025-12')!.label).toBe(
    'December 2025',
  );

  await act(async () =>
    tree.root.findByType(SelectField).props.onChange('2025-12'),
  );
  expect(state.month).toBe('2025-12');
  expect(expenseService.list).toHaveBeenLastCalledWith(
    'Inventory',
    '2025-12',
    expect.anything(),
  );

  await act(async () =>
    tree.root
      .findAllByProps({ accessibilityLabel: 'Maintenance' })[0]
      .props.onPress(),
  );
  expect(tree.root.findByType(SelectField).props.value).toBe('2025-12');
  expect(expenseService.list).toHaveBeenLastCalledWith(
    'Maintenance',
    '2025-12',
    expect.anything(),
  );

  await act(async () =>
    tree.root
      .findAllByProps({ accessibilityLabel: 'Others' })[0]
      .props.onPress(),
  );
  expect(expenseService.getOthers).toHaveBeenLastCalledWith('2025-12');
  expect(
    tree.root.findAll(node => node.props.children === 'December power bill'),
  ).not.toHaveLength(0);
});

test('a month with no expenses says so', async () => {
  await renderForm(<ExpensesScreen />);
  await act(async () =>
    tree.root.findByType(SelectField).props.onChange('2026-01'),
  );
  expect(
    tree.root.findAll(
      node => node.props.children === 'No expenses for this month.',
    ),
  ).not.toHaveLength(0);
});

test('maintenance expense details show the saved repair date as DD/MM/YYYY', async () => {
  jest.mocked(expenseService.list).mockResolvedValue([
    {
      id: '5',
      category: 'Maintenance',
      month: '2026-11',
      name: 'Oven',
      description: 'Replaced belt',
      amount: 80,
      repairDate: '15/11/2026',
      equipmentId: '1',
    },
  ]);
  await renderForm(<ExpensesScreen />);
  await act(async () =>
    tree.root
      .findAllByProps({ accessibilityLabel: 'Maintenance' })[0]
      .props.onPress(),
  );
  const texts = tree.root
    .findAll(node => Array.isArray(node.props.children))
    .map(node => node.props.children.join(''));
  expect(texts).toContain('Repair date: 15/11/2026');
});

test('keeps expense rows single-column and splits the Others tab into 2 panes on tablets', async () => {
  const sampleExpenses = [
    { id: '1', category: 'Inventory' as const, month: '2026-10', description: 'Flour', amount: 25 },
    { id: '2', category: 'Inventory' as const, month: '2026-10', description: 'Sugar', amount: 15 },
    { id: '3', category: 'Inventory' as const, month: '2026-10', description: 'Yeast', amount: 10 },
  ];
  jest.mocked(expenseService.list).mockResolvedValue(sampleExpenses);

  // Tablet viewport: Inventory tab renders 3 single-column ledger rows inside a scrollable list.
  const responsiveSpy = jest
    .spyOn(ResponsiveModule, 'useResponsive')
    .mockReturnValue(ResponsiveModule.getResponsiveInfo(768, 1024));
  await renderForm(<ExpensesScreen />);
  expect(tree.root.findByType(Screen).props.scroll).toBe(false);
  expect(
    tree.root.find(
      node => node.type === ScrollView && node.props.testID === 'expense-list-scroll',
    ),
  ).toBeDefined();
  const tabletItems = tree.root.findAll(
    node => node.type === View && node.props.testID === 'expense-list-item',
  );
  expect(tabletItems).toHaveLength(3);

  // Switching to Others tab on tablet places the Add form and list side-by-side.
  await act(async () =>
    tree.root
      .findAllByProps({ accessibilityLabel: 'Others' })[0]
      .props.onPress(),
  );
  const tabletSplit = tree.root.find(
    node => node.type === View && node.props.testID === 'expenses-others-layout',
  );
  expect(StyleSheet.flatten(tabletSplit.props.style).flexDirection).toBe('row');
  await act(async () => tree.unmount());

  // Phone viewport: Others tab stacks vertically.
  responsiveSpy.mockReturnValue(ResponsiveModule.getResponsiveInfo(390, 844));
  await renderForm(<ExpensesScreen />);
  await act(async () =>
    tree.root
      .findAllByProps({ accessibilityLabel: 'Others' })[0]
      .props.onPress(),
  );
  const phoneSplit = tree.root.find(
    node => node.type === View && node.props.testID === 'expenses-others-layout',
  );
  expect(StyleSheet.flatten(phoneSplit.props.style).flexDirection).not.toBe('row');
  responsiveSpy.mockRestore();
});

test('expense add forms use Screen variant="form" for centered tablet layout', async () => {
  await renderForm(<AddInventoryExpenseScreen />);
  expect(tree.root.findByType(Screen).props.variant).toBe('form');
  await act(async () => tree.unmount());

  await renderForm(<AddMaintenanceExpenseScreen />);
  expect(tree.root.findByType(Screen).props.variant).toBe('form');
});
