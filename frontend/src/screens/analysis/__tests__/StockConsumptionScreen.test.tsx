import React from 'react';
import { Text } from 'react-native';
import Renderer, { act } from 'react-test-renderer';
import {
  Banner,
  BarChart,
  Button,
  FilterChip,
  LineChart,
  SelectField,
  TextField,
} from '../../../components';
import { ApiLoadState } from '../../../components/ApiLoadState';
import { analysisService, ConsumptionReport } from '../../../services/analysisService';
import { fetchItems } from '../../../services/inventoryService';
import { StockConsumptionScreen } from '../StockConsumptionScreen';

jest.mock('../../../context/AuthContext', () => ({
  useAuth: () => ({ token: 'token', businessId: '7' }),
}));
jest.mock('@react-navigation/native', () => ({ useIsFocused: () => true }));
jest.mock('../../../components', () => ({
  Screen: ({ children }: { children: React.ReactNode }) => children,
  SelectField: () => null,
  TextField: () => null,
  Button: () => null,
  Banner: () => null,
  FilterChip: () => null,
  ChartCard: ({ children }: { children: React.ReactNode }) => children,
  BarChart: () => null,
  LineChart: () => null,
}));
jest.mock('../../../components/ApiLoadState', () => ({ ApiLoadState: () => null }));
jest.mock('../../../services/analysisService', () => ({
  analysisService: { consumption: jest.fn() },
}));
jest.mock('../../../services/inventoryService', () => ({
  fetchItems: jest.fn(),
}));

const consumption = jest.mocked(analysisService.consumption);
const items = jest.mocked(fetchItems);

const TODAY = new Date(2026, 10, 25); // 25 Nov 2026; "Last 3 months" = 27 Aug – 25 Nov

const ALL: ConsumptionReport = {
  from: '2026-08-27',
  to: '2026-11-25',
  previousFrom: '2026-05-28',
  previousTo: '2026-08-26',
  groupBy: 'WEEK',
  items: [
    {
      itemId: 2,
      name: 'Olive oil',
      unit: 'L',
      total: 78,
      perWeek: 6,
      previousTotal: 78,
      changePercent: 0,
      value: 1170,
      top: true,
    },
    {
      itemId: 1,
      name: 'Flour',
      unit: 'kg',
      total: 312,
      perWeek: 24,
      previousTotal: 260,
      changePercent: 20,
      value: 624,
      top: true,
    },
    {
      itemId: 3,
      name: 'Salt',
      unit: 'kg',
      total: 0,
      perWeek: 0,
      previousTotal: 4,
      changePercent: -100,
      value: null,
      top: false,
    },
  ],
  series: [],
};

const FLOUR: ConsumptionReport = {
  ...ALL,
  items: [ALL.items[1]],
  series: [
    { start: '2026-08-27', end: '2026-08-30', quantity: 10 },
    { start: '2026-08-31', end: '2026-09-06', quantity: 26.5 },
  ],
};

let tree: Renderer.ReactTestRenderer;

async function render() {
  await act(async () => {
    tree = Renderer.create(<StockConsumptionScreen today={TODAY} />);
  });
}

function texts(): string[] {
  return tree.root
    .findAllByType(Text)
    .map(t => [].concat(t.props.children).filter(c => typeof c === 'string' || typeof c === 'number').join(''));
}

function select(label: string) {
  return tree.root.findAllByType(SelectField).find(f => f.props.label === label)!;
}

async function choose(label: string, value: string) {
  await act(async () => select(label).props.onChange(value));
}

async function press(title: string) {
  await act(async () => {
    tree.root.findAllByType(Button).find(b => b.props.title === title)!.props.onPress();
  });
}

async function fill(label: string, value: string) {
  await act(async () => {
    tree.root.findAllByType(TextField).find(f => f.props.label === label)!.props.onChangeText(value);
  });
}

function lastQuery() {
  return consumption.mock.calls[consumption.mock.calls.length - 1][0];
}

beforeEach(() => {
  jest.clearAllMocks();
  items.mockResolvedValue([
    { itemId: 1, name: 'Flour', sku: '1', unit: 'kg', quantity: 40, low: false },
    { itemId: 2, name: 'Olive oil', sku: '1', unit: 'L', quantity: 5, low: true },
    { itemId: 3, name: 'Salt', sku: '1', unit: 'kg', quantity: 12, low: false },
  ]);
  consumption.mockImplementation(async query => (query.itemId === 1 ? FLOUR : ALL));
});
afterEach(async () => {
  await act(async () => tree?.unmount());
});

test('loads all items for the last 3 months by default', async () => {
  await render();

  expect(lastQuery()).toEqual({ from: '2026-08-27', to: '2026-11-25', groupBy: 'WEEK' });
  expect(select('Item').props.value).toBe('all');
  expect(select('Period').props.value).toBe('3m');
});

test('lists inventory items in the item picker, after "All items"', async () => {
  await render();

  expect(select('Item').props.options).toEqual([
    { label: 'All items', value: 'all' },
    { label: 'Flour', value: '1' },
    { label: 'Olive oil', value: '2' },
    { label: 'Salt', value: '3' },
  ]);
});

test('shows each item with its weekly rate, total and change, highest consumption first', async () => {
  await render();

  const shown = texts();
  expect(shown).toEqual(expect.arrayContaining(['Olive oil', '6 L/wk', 'Flour', '24 kg/wk', 'Salt', '0 kg/wk']));
  expect(shown.indexOf('Olive oil')).toBeLessThan(shown.indexOf('Flour'));
  expect(shown).toEqual(expect.arrayContaining(['312 kg total', '▲ +20.0%', '▼ -100.0%']));
});

test('marks the highest-consumption items', async () => {
  await render();

  expect(texts().filter(t => t === 'Top')).toHaveLength(2);
});

test('charts the top items by value when showing all items', async () => {
  await render();

  const chart = tree.root.findByType(BarChart);
  expect(chart.props.data).toEqual([
    { key: '2', label: 'Olive oil', value: 1170 },
    { key: '1', label: 'Flour', value: 624 },
  ]);
  expect(tree.root.findAllByType(LineChart)).toHaveLength(0);
  expect(tree.root.findAllByType(FilterChip)).toHaveLength(0);
});

test('shows usage over time for a selected item', async () => {
  await render();
  await choose('Item', '1');

  expect(lastQuery()).toEqual({ from: '2026-08-27', to: '2026-11-25', itemId: 1, groupBy: 'WEEK' });
  const chart = tree.root.findByType(LineChart);
  expect(chart.props.data).toEqual([
    { key: '2026-08-27', label: 'Aug 27', value: 10 },
    { key: '2026-08-31', label: 'Aug 31', value: 26.5 },
  ]);
  expect(chart.props.formatValue(26.5)).toBe('26.5 kg');
  expect(tree.root.findAllByType(BarChart)).toHaveLength(0);
});

test('regroups a selected item by day, week or month', async () => {
  await render();
  await choose('Item', '1');

  const chips = tree.root.findAllByType(FilterChip);
  expect(chips.map(c => c.props.title)).toEqual(['Day', 'Week', 'Month']);
  expect(chips[1].props.selected).toBe(true);

  await act(async () => chips[0].props.onPress());

  expect(lastQuery()).toEqual(expect.objectContaining({ itemId: 1, groupBy: 'DAY' }));
});

test('selects an item when its row is pressed', async () => {
  await render();

  const row = tree.root.find(
    n => n.props.accessibilityRole === 'button' && n.props.accessibilityLabel?.startsWith('Flour'),
  );
  await act(async () => row.props.onPress());

  expect(select('Item').props.value).toBe('1');
  expect(lastQuery()).toEqual(expect.objectContaining({ itemId: 1 }));
});

test('compares with the previous period of the same length', async () => {
  await render();

  expect(texts()).toContain('Compared with May 28, 2026 – Aug 26, 2026');
});

test('changing the period reloads with its default grouping', async () => {
  await render();
  await choose('Period', '7d');

  expect(lastQuery()).toEqual({ from: '2026-11-19', to: '2026-11-25', groupBy: 'DAY' });
});

test('applies a valid custom range', async () => {
  await render();
  await choose('Period', 'custom');
  await fill('Start date', '2026-10-01');
  await fill('End date', '2026-10-31');
  await press('Apply range');

  expect(lastQuery()).toEqual({ from: '2026-10-01', to: '2026-10-31', groupBy: 'DAY' });
});

test('rejects an invalid custom range without reloading', async () => {
  await render();
  await choose('Period', 'custom');
  const calls = consumption.mock.calls.length;
  await fill('Start date', '2025-01-01');
  await fill('End date', '2026-11-25');
  await press('Apply range');

  expect(tree.root.findByType(Banner).props.message).toBe('Choose a range of 366 days or less.');
  expect(consumption.mock.calls.length).toBe(calls);
});

test('shows load errors with a retry', async () => {
  consumption.mockRejectedValue(new Error('Offline'));
  await render();

  const state = tree.root.findByType(ApiLoadState);
  expect(state.props.error).toBe('Offline');

  consumption.mockResolvedValue(ALL);
  await act(async () => state.props.retry());
  expect(texts()).toContain('Flour');
});

test('explains when nothing was consumed', async () => {
  consumption.mockResolvedValue({ ...ALL, items: [] });
  await render();

  const state = tree.root.findByType(ApiLoadState);
  expect(state.props.empty).toBe(true);
  expect(state.props.emptyMessage).toBe('No stock was used, wasted or sold in this period.');
});

test('still works when the item list cannot be loaded', async () => {
  items.mockRejectedValue(new Error('Offline'));
  await render();

  expect(select('Item').props.options).toEqual([{ label: 'All items', value: 'all' }]);
  expect(texts()).toContain('Flour');
});
