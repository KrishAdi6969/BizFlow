import React from 'react';
import { Text } from 'react-native';
import Renderer, { act } from 'react-test-renderer';
import AsyncStorage from '@react-native-async-storage/async-storage';
import { ChartCard, LineChart, SelectField } from '../../../components';
import { forecastService, InventoryForecast, ItemForecast } from '../../../services/forecastService';
import { ForecastScreen, HORIZON_STORAGE_KEY } from '../ForecastScreen';

jest.mock('../../../context/AuthContext', () => ({
  useAuth: () => ({ token: 'token', businessId: '7' }),
}));
jest.mock('@react-navigation/native', () => ({ useIsFocused: () => true }));
jest.mock('../../../components', () => ({
  Screen: ({ children }: { children: React.ReactNode }) => children,
  SelectField: () => null,
  ChartCard: ({ children }: { children: React.ReactNode }) => children,
  LineChart: () => null,
}));
jest.mock('../../../components/ApiLoadState', () => ({ ApiLoadState: () => null }));
jest.mock('../../../services/forecastService', () => ({
  forecastService: { forecast: jest.fn() },
}));

const forecast = jest.mocked(forecastService.forecast);

const base: Omit<ItemForecast, 'itemId' | 'name' | 'status' | 'atRisk'> = {
  sku: '1',
  unit: 'kg',
  onHand: 10,
  minLevel: 5,
  dailyUsage: 3.4,
  daysLeft: 2.9,
  depletionDate: '2026-12-01',
  suggestedReorder: null,
  historyDays: 30,
  removals: 6,
};

const FLOUR: ItemForecast = {
  ...base,
  itemId: 1,
  name: 'Flour',
  status: 'RUNS_OUT_SOON',
  atRisk: true,
  suggestedReorder: 43,
};
const SUGAR: ItemForecast = {
  ...base,
  itemId: 2,
  name: 'Sugar',
  status: 'RUNS_OUT_SOON',
  atRisk: true,
  daysLeft: 5.2,
  depletionDate: '2026-12-04',
};
const SALT: ItemForecast = {
  ...base,
  itemId: 3,
  name: 'Salt',
  status: 'OK',
  atRisk: false,
  onHand: 100,
  dailyUsage: 1,
  daysLeft: 100,
  depletionDate: '2027-03-09',
};
const YEAST: ItemForecast = {
  ...base,
  itemId: 4,
  name: 'Yeast',
  status: 'INSUFFICIENT_DATA',
  atRisk: false,
  dailyUsage: null,
  daysLeft: null,
  depletionDate: null,
};

const REPORT: InventoryForecast = {
  asOf: '2026-11-29',
  horizonDays: 14,
  lookbackDays: 90,
  atRiskCount: 2,
  items: [FLOUR, SUGAR, SALT, YEAST],
};

async function render() {
  let root!: Renderer.ReactTestRenderer;
  await act(async () => {
    root = Renderer.create(<ForecastScreen />);
  });
  return root.root;
}

function texts(root: Renderer.ReactTestInstance): string {
  return root
    .findAllByType(Text)
    .map(t => [t.props.children].flat().join(''))
    .join('\n');
}

beforeEach(async () => {
  jest.clearAllMocks();
  await AsyncStorage.removeItem(HORIZON_STORAGE_KEY);
  forecast.mockResolvedValue(REPORT);
});

test('loads a 14-day warning period by default and highlights items running out', async () => {
  const root = await render();

  expect(forecast).toHaveBeenCalledWith(14, expect.anything());
  const shown = texts(root);
  expect(shown).toContain('Flour runs out');
  expect(shown).toContain('~2 days');
  expect(shown).toContain('Sugar runs out');
  expect(shown).toContain('~5 days');
  expect(shown).toContain('Est. Dec 1, 2026 · 10 kg left · uses 3.4 kg/day');
  expect(shown).toContain('Suggested reorder: 43 kg flour');
});

test('lists the other items, marking those with insufficient data', async () => {
  const root = await render();

  const shown = texts(root);
  expect(shown).toContain('Other items');
  expect(shown).toContain('Salt');
  expect(shown).toContain('~100 days');
  expect(shown).toContain('Insufficient data');
  expect(shown).toContain('needs at least 7 days of history and 3 removals');
});

test('charts the most urgent item and switches when another item is tapped', async () => {
  const root = await render();

  expect(root.findByType(ChartCard).props.title).toBe('Projected stock · Flour (kg)');
  const points = root.findByType(LineChart).props.data;
  expect(points[0]).toEqual(expect.objectContaining({ label: 'Nov 29', value: 10 }));
  expect(points[points.length - 1].value).toBe(0);

  await act(async () => {
    root.findByProps({ testID: 'forecast-3' }).props.onPress();
  });

  expect(root.findByType(ChartCard).props.title).toBe('Projected stock · Salt (kg)');
});

test('changing the warning period reloads the forecast and remembers it', async () => {
  const root = await render();

  await act(async () => {
    root.findByType(SelectField).props.onChange('30');
  });

  expect(forecast).toHaveBeenLastCalledWith(30, expect.anything());
  expect(await AsyncStorage.getItem(HORIZON_STORAGE_KEY)).toBe('30');
});

test('uses the remembered warning period', async () => {
  await AsyncStorage.setItem(HORIZON_STORAGE_KEY, '7');

  await render();

  expect(forecast).toHaveBeenCalledWith(7, expect.anything());
  expect(forecast).not.toHaveBeenCalledWith(14, expect.anything());
});

test('says so when nothing runs out in the period', async () => {
  forecast.mockResolvedValue({ ...REPORT, atRiskCount: 0, items: [SALT, YEAST] });

  const root = await render();

  expect(texts(root)).toContain('Nothing is expected to run out in the next 14 days.');
  expect(texts(root)).not.toContain('Suggested reorder');
});
