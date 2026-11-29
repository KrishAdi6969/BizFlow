import React from 'react';
import { Text } from 'react-native';
import Renderer, { act } from 'react-test-renderer';
import { Banner, Button, SelectField, TextField } from '../../../components';
import { anomalyService, Anomaly, AnomalyReview } from '../../../services/anomalyService';
import { AnomaliesScreen } from '../AnomaliesScreen';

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
}));
jest.mock('../../../components/ApiLoadState', () => ({ ApiLoadState: () => null }));
jest.mock('../../../services/anomalyService', () => ({
  ...jest.requireActual('../../../services/anomalyService'),
  anomalyService: { list: jest.fn(), reviews: jest.fn(), markReviewed: jest.fn() },
}));

const list = jest.mocked(anomalyService.list);
const reviews = jest.mocked(anomalyService.reviews);
const markReviewed = jest.mocked(anomalyService.markReviewed);

const TODAY = new Date(2026, 10, 29); // 29 Nov 2026; "Last 90 days" = 1 Sep – 29 Nov

const FLOUR: Anomaly = {
  transactionId: 42,
  itemId: 1,
  itemName: 'Flour',
  unit: 'kg',
  supplier: 'Harbour Dry Goods',
  purchaser: 'Sam Lee',
  date: '2026-11-05',
  quantity: 30,
  unitCost: 2,
  amount: 60,
  types: ['HIGH_QUANTITY', 'HIGH_SPEND'],
  reasons: ['Quantity 30 kg is 3× the usual 10 kg.', 'Spend of $60.00 is 3× the usual $20.00.'],
};

const REVIEW: AnomalyReview = {
  id: 5,
  transactionId: 42,
  itemName: 'Flour',
  unit: 'kg',
  supplier: 'Harbour Dry Goods',
  purchaser: 'Sam Lee',
  purchaseDate: '2026-11-05',
  quantity: 30,
  unitCost: 2,
  amount: 60,
  types: ['HIGH_QUANTITY', 'HIGH_SPEND'],
  reasons: FLOUR.reasons,
  outcome: 'VALID',
  note: 'Catering order',
  reviewedBy: 'Alex Manager',
  reviewedAt: '2026-11-29T15:00:00Z',
};

async function render() {
  let root!: Renderer.ReactTestRenderer;
  await act(async () => {
    root = Renderer.create(<AnomaliesScreen today={TODAY} />);
  });
  return root.root;
}

function texts(root: Renderer.ReactTestInstance): string {
  return root
    .findAllByType(Text)
    .map(t => [t.props.children].flat().join(''))
    .join('\n');
}

beforeEach(() => {
  jest.clearAllMocks();
  list.mockResolvedValue({ start: '2026-09-01', end: '2026-11-29', anomalies: [FLOUR] });
  reviews.mockResolvedValue([]);
});

test('loads the last 90 days and shows each anomaly with item, purchaser, date, amount and reasons', async () => {
  const root = await render();

  expect(list).toHaveBeenCalledWith('2026-09-01', '2026-11-29', expect.anything());
  const shown = texts(root);
  expect(shown).toContain('Flour · High quantity, High spend');
  expect(shown).toContain('Nov 5, 2026 · Purchased by Sam Lee');
  expect(shown).toContain('30 kg × $2.00 = $60.00 · Harbour Dry Goods');
  expect(shown).toContain('• Quantity 30 kg is 3× the usual 10 kg.');
  expect(shown).toContain('• Spend of $60.00 is 3× the usual $20.00.');
  expect(shown).toContain('No anomalies have been reviewed yet.');
});

test('changing the period reloads the anomalies', async () => {
  const root = await render();

  await act(async () => {
    root.findByType(SelectField).props.onChange('30d');
  });

  expect(list).toHaveBeenLastCalledWith('2026-10-31', '2026-11-29', expect.anything());
});

test('says so when nothing unusual was bought', async () => {
  list.mockResolvedValue({ start: '2026-09-01', end: '2026-11-29', anomalies: [] });

  const root = await render();

  expect(texts(root)).toContain('No unusual purchases in this period.');
});

test('marking an anomaly valid moves it to the review history', async () => {
  markReviewed.mockResolvedValue(REVIEW);
  const root = await render();

  await act(async () => {
    root.findByProps({ accessibilityLabel: 'Review Flour purchase' }).props.onPress();
  });
  await act(async () => {
    root.findByType(TextField).props.onChangeText('Catering order');
  });
  await act(async () => {
    root.findAllByType(Button).find(b => b.props.title === 'Mark valid')!.props.onPress();
  });

  expect(markReviewed).toHaveBeenCalledWith(42, 'VALID', 'Catering order');
  const shown = texts(root);
  expect(shown).not.toContain('Flour · High quantity, High spend');
  expect(shown).toContain('No unusual purchases in this period.');
  expect(shown).toMatch(/\d\d\/\d\d {2}Marked valid - Alex Manager/);
  expect(shown).toContain('Flour · $60.00 · Nov 5, 2026 · Sam Lee');
  expect(shown).toContain('“Catering order”');
});

test('keeps the anomaly open and shows the error when the review fails', async () => {
  markReviewed.mockRejectedValue(new Error('This anomaly has already been reviewed.'));
  const root = await render();

  await act(async () => {
    root.findByProps({ accessibilityLabel: 'Review Flour purchase' }).props.onPress();
  });
  await act(async () => {
    root.findAllByType(Button).find(b => b.props.title === 'Mark as error')!.props.onPress();
  });

  expect(markReviewed).toHaveBeenCalledWith(42, 'ERROR', '');
  expect(root.findByType(Banner).props.message).toBe('This anomaly has already been reviewed.');
  expect(texts(root)).toContain('Flour · High quantity, High spend');
});

test('cancel closes the review panel', async () => {
  const root = await render();

  await act(async () => {
    root.findByProps({ accessibilityLabel: 'Review Flour purchase' }).props.onPress();
  });
  expect(root.findAllByType(Button)).toHaveLength(2);

  await act(async () => {
    root.findByProps({ accessibilityLabel: 'Cancel review' }).props.onPress();
  });

  expect(root.findAllByType(Button)).toHaveLength(0);
});

test('shows reviews loaded from the audit history', async () => {
  list.mockResolvedValue({ start: '2026-09-01', end: '2026-11-29', anomalies: [] });
  reviews.mockResolvedValue([{ ...REVIEW, outcome: 'ERROR', note: null }]);

  const root = await render();

  expect(texts(root)).toMatch(/Marked as error - Alex Manager/);
});
