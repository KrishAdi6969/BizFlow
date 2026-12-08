import React from 'react';
import { Text } from 'react-native';
import ReactTestRenderer from 'react-test-renderer';
import { Button } from '../../../components/Button';
import { FilterChip } from '../../../components/FilterChip';
import { fetchHistory, SessionExpiredError, type StockHistoryEntry } from '../../../services/inventoryService';
import { InventoryHistory } from '../InventoryHistory';

const mockSignOut = jest.fn();
let mockParams: { itemId: number; itemName: string; sku: string; unit: string } | undefined;
jest.mock('@react-navigation/native', () => ({
  useNavigation: () => ({ goBack: jest.fn() }),
  useRoute: () => ({ params: mockParams }),
  useFocusEffect: (callback: () => void) => {
    require('react').useEffect(callback, [callback]);
  },
}));
jest.mock('../../../context/AuthContext', () => ({
  useAuth: () => ({ token: 'token', businessId: '7', signOut: mockSignOut }),
}));
jest.mock('../../../services/inventoryService', () => ({
  ...jest.requireActual('../../../services/inventoryService'),
  fetchHistory: jest.fn(),
}));

const history = jest.mocked(fetchHistory);
const receipt: StockHistoryEntry = {
  id: 1, itemId: 2, itemName: 'Flour', sku: '1', unit: 'kg', type: 'RECEIVE',
  quantityChange: 5, quantityBefore: 3, quantityAfter: 8, supplier: 'Acme',
  unitCost: 2.5, reason: null, note: null, transactionDate: '2026-11-20',
  createdAt: '2026-11-20T12:00:00Z', recordedBy: 'Sam',
};
const removal: StockHistoryEntry = {
  ...receipt, id: 51, type: 'REMOVE', quantityChange: -2, quantityBefore: 8,
  quantityAfter: 6, reason: 'USED', note: 'Used for baking',
};
let renderer: ReactTestRenderer.ReactTestRenderer | undefined;

async function render() {
  await ReactTestRenderer.act(async () => {
    renderer = ReactTestRenderer.create(<InventoryHistory />);
  });
}

const text = () => renderer!.root.findAllByType(Text)
  .map(node => [node.props.children].flat().join(''));

beforeEach(() => {
  jest.resetAllMocks();
  mockParams = undefined;
});

afterEach(async () => {
  await ReactTestRenderer.act(async () => renderer?.unmount());
  renderer = undefined;
});

test('appends a second page and replaces results when a filter changes', async () => {
  history.mockResolvedValueOnce(Array.from({ length: 50 }, (_, i) => ({ ...receipt, id: i + 1 })))
    .mockResolvedValueOnce([removal]).mockResolvedValueOnce([removal]);
  await render();
  expect(text()).toEqual(expect.arrayContaining(['From Acme', 'Cost 2.50 per item', '20/11/2026 · by Sam']));
  await ReactTestRenderer.act(async () => renderer!.root.findByType(Button).props.onPress());
  expect(history).toHaveBeenLastCalledWith(
    { token: 'token', businessId: 7 }, { itemId: undefined, type: undefined, page: 1, size: 50 },
  );
  expect(text()).toEqual(expect.arrayContaining(['Stock received', 'Stock removed', 'Reason: Used', 'Note: Used for baking']));
  const out = renderer!.root.findAllByType(FilterChip).find(chip => chip.props.title === 'Out')!;
  await ReactTestRenderer.act(async () => out.props.onPress());
  expect(history).toHaveBeenLastCalledWith(expect.anything(), { itemId: undefined, type: 'REMOVE', page: 0, size: 50 });
  expect(text()).not.toContain('Stock received');
});

test('shows an empty result for a specific item', async () => {
  mockParams = { itemId: 2, itemName: 'Flour', sku: '1', unit: 'kg' };
  history.mockResolvedValue([]);
  await render();
  expect(history).toHaveBeenCalledWith(expect.anything(), expect.objectContaining({ itemId: 2 }));
  expect(text()).toContain('No transactions yet.');
});

test('shows a session failure and signs out', async () => {
  const error = new SessionExpiredError();
  history.mockRejectedValue(error);
  await render();
  expect(text()).toContain(error.message);
  expect(mockSignOut).toHaveBeenCalledTimes(1);
});
