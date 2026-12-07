import React from 'react';
import { Text } from 'react-native';
import ReactTestRenderer from 'react-test-renderer';
import { Button, FilterChip, SearchSelectField, SelectField, TextField } from '../../../components';
import { analysisService } from '../../../services/analysisService';
import { procurementService, type ProcurementSpending } from '../../../services/procurementService';
import { ProcurementSpendingScreen } from '../ProcurementSpendingScreen';
import { SupplierComparisonScreen } from '../SupplierComparisonScreen';
import { SupplierPriceChart } from '../SupplierPriceChart';

jest.mock('@react-navigation/native', () => ({
  useNavigation: () => ({ goBack: jest.fn() }),
  useIsFocused: () => true,
}));
jest.mock('../../../context/AuthContext', () => ({
  useAuth: () => ({ token: 'token', businessId: '7' }),
}));
jest.mock('../../../services/analysisService', () => ({
  analysisService: { compareSuppliers: jest.fn(), searchItems: jest.fn() },
}));
jest.mock('../../../services/procurementService', () => ({
  procurementService: { spending: jest.fn() },
}));

const spending = jest.mocked(procurementService.spending);
const compare = jest.mocked(analysisService.compareSuppliers);
const search = jest.mocked(analysisService.searchItems);
const breakdown = { name: 'Acme', total: 30, previousTotal: 20, share: 1, changePercent: 50 };
const report: ProcurementSpending = {
  start: '2026-10-01', end: '2026-10-30', previousStart: '2026-09-01', previousEnd: '2026-09-30',
  total: 30, previousTotal: 20, changePercent: 50, purchaseCount: 1,
  suppliers: [breakdown], categories: [{ ...breakdown, name: 'Baking', changePercent: -10 }],
  series: [{ periodStart: '2026-10-01', total: 30 }],
};
const supplier = {
  name: 'Acme', latestUnitCost: 2.5, latestReceiptDate: '2026-10-03', quantityReceived: 12,
  priceTrend: [{ monthStart: '2026-10-01', weightedUnitCost: 2.5 }],
  dailyPriceTrend: [{ date: '2026-10-03', weightedUnitCost: 2.5 }],
};

let renderer: ReactTestRenderer.ReactTestRenderer | undefined;
const root = () => renderer!.root;
const texts = () => root().findAllByType(Text).map(node => [node.props.children].flat().join(''));
async function render(screen: React.ReactElement) {
  await ReactTestRenderer.act(async () => { renderer = ReactTestRenderer.create(screen); });
}
async function field(label: string, value: string) {
  await ReactTestRenderer.act(async () =>
    root().findAllByType(TextField).find(node => node.props.label === label)!.props.onChangeText(value));
}
async function button(title: string) {
  await ReactTestRenderer.act(async () =>
    root().findAllByType(Button).find(node => node.props.title === title)!.props.onPress());
}
async function chip(title: string) {
  await ReactTestRenderer.act(async () =>
    root().findAllByType(FilterChip).find(node => node.props.title === title)!.props.onPress());
}
async function period(value: string) {
  await ReactTestRenderer.act(async () => root().findByType(SelectField).props.onChange(value));
}
async function selectItem() {
  await ReactTestRenderer.act(async () =>
    root().findByType(SearchSelectField).props.onChange({ label: 'Flour', value: '5' }));
}

beforeEach(() => {
  jest.resetAllMocks();
  jest.useFakeTimers({ now: new Date(2026, 10, 20, 12), doNotFake: ['nextTick', 'setImmediate'] });
});
afterEach(async () => {
  await ReactTestRenderer.act(async () => renderer?.unmount());
  renderer = undefined;
  jest.useRealTimers();
});

test('procurement changes preset and grouping, and rejects a reversed custom range', async () => {
  spending.mockResolvedValue(report);
  await render(<ProcurementSpendingScreen />);
  expect(texts()).toEqual(expect.arrayContaining(['Total spend', 'Acme', 'Baking']));
  expect(spending).toHaveBeenLastCalledWith(expect.objectContaining({ end: '2026-11-20', groupBy: 'month' }), expect.anything());
  await period('7d');
  expect(spending).toHaveBeenLastCalledWith({ start: '2026-11-14', end: '2026-11-20', groupBy: 'day' }, expect.anything());
  await chip('Week');
  expect(spending).toHaveBeenLastCalledWith(expect.objectContaining({ groupBy: 'week' }), expect.anything());
  await period('custom');
  await field('Start date', '2026-11-12');
  await field('End date', '2026-11-11');
  const calls = spending.mock.calls.length;
  await button('Apply range');
  expect(spending).toHaveBeenCalledTimes(calls);
  await field('End date', '2026-11-20');
  await button('Apply range');
  expect(spending).toHaveBeenLastCalledWith({ start: '2026-11-12', end: '2026-11-20', groupBy: 'week' }, expect.anything());
});

test('procurement retries errors and shows a report with no purchases', async () => {
  spending.mockRejectedValueOnce(new Error('Spending unavailable')).mockResolvedValue({
    ...report, suppliers: [], categories: [], series: [], purchaseCount: 0, changePercent: null,
  });
  await render(<ProcurementSpendingScreen />);
  expect(texts()).toContain('Spending unavailable');
  await button('Retry');
  expect(texts()).toContain('No purchases in this period.');
});

test('supplier comparison loads only after selection and switches between monthly and daily price data', async () => {
  compare.mockResolvedValue({
    unit: 'kg',
    suppliers: [supplier, {
      ...supplier, name: 'Other', latestUnitCost: null, priceTrend: [], dailyPriceTrend: [],
    }],
  });
  search.mockResolvedValue({
    items: [{ itemId: 5, name: 'Flour', sku: '1', unit: 'kg' }, { itemId: 6, name: 'Salt', sku: null, unit: 'kg' }],
    hasMore: true,
  });
  await render(<SupplierComparisonScreen />);
  expect(compare).not.toHaveBeenCalled();
  const signal = new AbortController().signal;
  await expect(root().findByType(SearchSelectField).props.loadPage('fl', 1, signal)).resolves.toEqual({
    options: [{ label: 'Flour (1 kg)', value: '5' }, { label: 'Salt', value: '6' }], hasMore: true,
  });
  expect(search).toHaveBeenCalledWith('fl', 1, 20, signal);
  await selectItem();
  expect(compare).toHaveBeenLastCalledWith(expect.objectContaining({ itemId: 5 }), expect.anything());
  expect(texts()).toEqual(expect.arrayContaining(['Acme', 'Other', '2.50', '\u2014']));
  const chart = () => root().findByType(SupplierPriceChart).props;
  expect(chart().suppliers.map((entry: { name: string }) => entry.name)).toEqual(['Acme']);
  expect(chart().suppliers[0].prices.get('2026-10-01')).toBe(2.5);
  await chip('Daily');
  expect(chart().periods).toEqual([{ key: '2026-10-03', label: '2026-10-03' }]);
  await chip('Monthly');
  expect(chart().suppliers[0].prices.get('2026-10-01')).toBe(2.5);
});

test('shows empty supplier results and leaves the query unchanged for invalid dates', async () => {
  compare.mockResolvedValue({
    unit: 'kg', suppliers: [],
  });
  await render(<SupplierComparisonScreen />);
  await selectItem();
  expect(texts()).toContain('No supplier receipts were found for this item and date range.');
  await field('Start date', 'invalid');
  await button('Apply range');
  expect(compare).toHaveBeenCalledTimes(1);
  await field('Start date', '2026-10-01');
  await button('Apply range');
  expect(compare).toHaveBeenLastCalledWith({ itemId: 5, start: '2026-10-01', end: '2026-11-20' }, expect.anything());
});
