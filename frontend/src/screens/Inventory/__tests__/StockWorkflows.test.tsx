import React from 'react';
import { Text } from 'react-native';
import ReactTestRenderer from 'react-test-renderer';
import { Button } from '../../../components/Button';
import { SelectField } from '../../../components/SelectField';
import { TextField } from '../../../components/TextField';
import { TextLink } from '../../../components/TextLink';
import {
  adjustStock, createItem, fetchCategories, fetchItem, receiveStock, removeStock,
  SessionExpiredError, updateItem, type ItemDetail,
} from '../../../services/inventoryService';
import { AddEditItem } from '../AddEditItem';
import { AdjustStock } from '../AdjustStock';
import { InventoryItemDetail } from '../InventoryItemDetail';
import { ReceiveStock } from '../ReceiveStock';
import { RemoveStock } from '../RemoveStock';

const mockGoBack = jest.fn();
const mockNavigate = jest.fn();
const mockSignOut = jest.fn();
let mockToken: string | null;
let mockBusinessId: string | null;
let mockParams: object | undefined;

jest.mock('@react-navigation/native', () => ({
  useNavigation: () => ({ goBack: mockGoBack }),
  useRoute: () => ({ params: mockParams }),
  useFocusEffect: (callback: () => void) => require('react').useEffect(callback, [callback]),
}));
jest.mock('../../../navigation/routes', () => ({
  useAppNavigation: () => ({ goBack: mockGoBack, navigate: mockNavigate }),
}));
jest.mock('../../../context/AuthContext', () => ({
  useAuth: () => ({ token: mockToken, businessId: mockBusinessId, signOut: mockSignOut }),
}));
jest.mock('../../../services/inventoryService', () => ({
  ...jest.requireActual('../../../services/inventoryService'),
  adjustStock: jest.fn(), createItem: jest.fn(), fetchCategories: jest.fn(),
  fetchItem: jest.fn(), receiveStock: jest.fn(), removeStock: jest.fn(), updateItem: jest.fn(),
}));

const auth = { token: 'token', businessId: 7 };
const item: ItemDetail = {
  id: 5, name: 'Flour', sku: '1', unit: 'kg', quantity: 4, minLevel: 2,
  categoryId: 3, categoryName: 'Baking', description: null, low: false,
};
const stockParams = { itemId: 5, itemName: 'Flour', sku: '1', unit: 'kg' };
let renderer: ReactTestRenderer.ReactTestRenderer | undefined;

async function render(screen: React.ReactElement) {
  await ReactTestRenderer.act(async () => {
    renderer = ReactTestRenderer.create(screen);
  });
}
const root = () => renderer!.root;
const text = () => root().findAllByType(Text).map(node => [node.props.children].flat().join(''));
async function fill(label: string, value: string) {
  await ReactTestRenderer.act(async () => {
    root().findAllByType(TextField).find(field => field.props.label === label)!.props.onChangeText(value);
  });
}
async function choose(value: string) {
  await ReactTestRenderer.act(async () => root().findByType(SelectField).props.onChange(value));
}
async function press(title?: string) {
  const button = root().findAllByType(Button).find(node => !title || node.props.title === title)!;
  await ReactTestRenderer.act(async () => { await button.props.onPress(); });
}

beforeEach(() => {
  jest.resetAllMocks();
  mockToken = 'token';
  mockBusinessId = '7';
  mockParams = { ...stockParams, current: 4, available: 4 };
  jest.mocked(fetchItem).mockResolvedValue(item);
  jest.mocked(fetchCategories).mockResolvedValue([{ id: 3, name: 'Baking' }]);
});
afterEach(async () => {
  await ReactTestRenderer.act(async () => renderer?.unmount());
  renderer = undefined;
});

test('validates unchanged counts, missing reasons, and required Other notes', async () => {
  await render(<AdjustStock />);
  await fill('Counted quantity (items)', '4');
  await press();
  expect(text()).toEqual(expect.arrayContaining(['Matches the current quantity; nothing to adjust.', 'Please select a reason.']));
  await fill('Counted quantity (items)', '5');
  await choose('OTHER');
  await press();
  expect(text()).toContain('Please explain the adjustment.');
  await fill('Note', 'x'.repeat(256));
  await press();
  expect(text()).toContain('At most 255 characters.');
  expect(adjustStock).not.toHaveBeenCalled();
  await fill('Note', ' Recounted ');
  await press();
  expect(adjustStock).toHaveBeenCalledWith(auth, 5, { countedQuantity: 5, reason: 'OTHER', note: 'Recounted' });
  expect(mockGoBack).toHaveBeenCalledTimes(1);
});

test('accepts a count of zero and signs out on an expired adjustment session', async () => {
  jest.mocked(adjustStock).mockRejectedValue(new SessionExpiredError());
  await render(<AdjustStock />);
  await fill('Counted quantity (items)', '0');
  await choose('DAMAGED');
  await press();
  expect(adjustStock).toHaveBeenCalledWith(auth, 5, { countedQuantity: 0, reason: 'DAMAGED', note: undefined });
  expect(mockSignOut).toHaveBeenCalledTimes(1);
  expect(mockGoBack).not.toHaveBeenCalled();
});

test('rejects removals above stock and sends the exact available quantity', async () => {
  await render(<RemoveStock />);
  await fill('Quantity removed (items)', '5');
  await press();
  expect(text()).toEqual(expect.arrayContaining(['Exceeds available (4)', 'Please select a reason.']));
  await choose('USED');
  await fill('Quantity removed (items)', '4');
  await fill('Note', 'x'.repeat(256));
  await press();
  expect(text()).toContain('At most 255 characters.');
  expect(removeStock).not.toHaveBeenCalled();
  await fill('Note', ' Production ');
  jest.mocked(removeStock).mockRejectedValueOnce(new SessionExpiredError());
  await press();
  expect(mockSignOut).toHaveBeenCalledTimes(1);
  await press();
  expect(removeStock).toHaveBeenLastCalledWith(auth, 5, { quantity: 4, reason: 'USED', note: 'Production' });
  expect(mockGoBack).toHaveBeenCalledTimes(1);
});

test('formats receipt fields and leaves the form open when a request fails', async () => {
  await render(<ReceiveStock />);
  await fill('Quantity received (items)', '3');
  await fill('Date', '01/11/2026');
  await fill('Cost per unit', '2.50');
  await fill('Supplier', 'x'.repeat(101));
  await press();
  expect(text()).toContain('At most 100 characters.');
  expect(receiveStock).not.toHaveBeenCalled();
  await fill('Supplier', ' Acme ');
  jest.mocked(receiveStock).mockRejectedValueOnce(new SessionExpiredError());
  await press();
  expect(mockSignOut).toHaveBeenCalledTimes(1);
  expect(mockGoBack).not.toHaveBeenCalled();
  await press();
  expect(receiveStock).toHaveBeenLastCalledWith(auth, 5, {
    quantity: 3, supplier: 'Acme', transactionDate: '2026-11-01', unitCost: 2.5,
  });
  expect(mockGoBack).toHaveBeenCalledTimes(1);
});

test('validates and creates a new item, including its opening quantity', async () => {
  mockParams = undefined;
  await render(<AddEditItem />);
  await press();
  expect(text()).toContain('Please select a category');
  expect(createItem).not.toHaveBeenCalled();
  await ReactTestRenderer.act(async () => root().findByType(TextLink).props.onPress());
  expect(mockNavigate).toHaveBeenCalledWith('Categories');
  await fill('Item name', ' Flour ');
  await fill('SKU (pack size)', '0,5');
  await choose('3');
  await fill('Unit', ' kg ');
  await fill('Opening quantity (items)', '0');
  await fill('Min. level (items)', '2');
  await press();
  expect(createItem).toHaveBeenCalledWith(auth, {
    name: 'Flour', sku: 0.5, categoryId: 3, unit: 'kg', quantity: 0, minLevel: 2,
  });
  expect(mockGoBack).toHaveBeenCalledTimes(1);
});

test('loads an existing item and keeps edits available after a failed save', async () => {
  jest.mocked(updateItem).mockRejectedValueOnce(new SessionExpiredError());
  await render(<AddEditItem />);
  expect(root().findAllByType(TextField).map(field => field.props.label)).not.toContain('Opening quantity (items)');
  await fill('Item name', 'Bread flour');
  await press();
  expect(updateItem).toHaveBeenCalledWith(auth, 5, {
    name: 'Bread flour', sku: 1, categoryId: 3, unit: 'kg', minLevel: 2,
  });
  expect(mockSignOut).toHaveBeenCalledTimes(1);
  expect(mockGoBack).not.toHaveBeenCalled();
});

test('routes item detail actions with the correct item and stock context', async () => {
  await render(<InventoryItemDetail />);
  for (const title of ['Edit', 'Receive', 'Stock out', 'Adjust', 'History']) await press(title);
  expect(mockNavigate.mock.calls).toEqual([
    ['AddEditItem', { itemId: 5 }],
    ['ReceiveStock', stockParams],
    ['RemoveStock', { ...stockParams, available: 4 }],
    ['AdjustStock', { ...stockParams, current: 4 }],
    ['InventoryHistory', stockParams],
  ]);
});

test('hides stock removal when the item is out of stock and handles a missing SKU', async () => {
  jest.mocked(fetchItem).mockResolvedValue({ ...item, sku: null, quantity: 0 });
  await render(<InventoryItemDetail />);
  expect(root().findAllByType(Button).map(button => button.props.title)).not.toContain('Stock out');
  expect(text()).toContain('-');
});

test('reports item detail load failures and signs out on session expiry', async () => {
  jest.mocked(fetchItem).mockRejectedValue(new SessionExpiredError());
  await render(<InventoryItemDetail />);
  expect(text()).toContain('Your session has expired. Please log in again.');
  expect(mockSignOut).toHaveBeenCalledTimes(1);
});

test.each([AdjustStock, RemoveStock, ReceiveStock])('blocks stock requests without a business session', async Screen => {
  mockBusinessId = null;
  await render(<Screen />);
  if (Screen === AdjustStock) {
    await fill('Counted quantity (items)', '3');
    await choose('DAMAGED');
  } else if (Screen === RemoveStock) {
    await fill('Quantity removed (items)', '3');
    await choose('USED');
  } else {
    await fill('Quantity received (items)', '3');
    await fill('Cost per unit', '1');
  }
  await press();
  expect(adjustStock).not.toHaveBeenCalled();
  expect(removeStock).not.toHaveBeenCalled();
  expect(receiveStock).not.toHaveBeenCalled();
  expect(mockGoBack).not.toHaveBeenCalled();
});
