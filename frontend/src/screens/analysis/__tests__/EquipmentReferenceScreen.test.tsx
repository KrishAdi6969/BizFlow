import React from 'react';
import Renderer, { act } from 'react-test-renderer';
import { Text } from 'react-native';
import {
  Banner,
  Button,
  SelectField,
  TextField,
} from '../../../components';
import { equipmentService } from '../../../services/equipmentService';
import {
  EquipmentReferenceScreen,
  validateRepairDate,
} from '../EquipmentReferenceScreen';

jest.mock('../../../context/AuthContext', () => ({
  useAuth: () => ({ token: 'token', businessId: '7' }),
}));
jest.mock('@react-navigation/native', () => ({ useIsFocused: () => true }));
jest.mock('../../../components', () => ({
  Screen: ({ children }: { children: React.ReactNode }) => children,
  TextField: () => null,
  SelectField: () => null,
  Button: () => null,
  Banner: () => null,
}));
jest.mock('../../../components/ApiLoadState', () => ({
  ApiLoadState: () => null,
}));
jest.mock('../../../services/equipmentService', () => ({
  equipmentService: { list: jest.fn(), updateRepairDate: jest.fn() },
}));
const list = jest.mocked(equipmentService.list);
const updateRepairDate = jest.mocked(equipmentService.updateRepairDate);
const oven = { id: 1, name: 'Oven', company: 'Samsung', cost: 1200 };
const fridge = {
  id: 2,
  name: 'Fridge',
  company: 'LG',
  cost: 900,
  lastRepairDate: '2026-11-15',
};

let tree: Renderer.ReactTestRenderer;
async function render() {
  await act(async () => {
    tree = Renderer.create(<EquipmentReferenceScreen />);
  });
}
const dateField = () =>
  tree.root
    .findAllByType(TextField)
    .find(field => field.props.label === 'Latest repair date')!;
const texts = () =>
  tree.root.findAllByType(Text).map(node => node.props.children);
async function save() {
  await act(async () => tree.root.findByType(Button).props.onPress());
}

beforeEach(() => {
  list.mockResolvedValue([oven, fridge]);
  updateRepairDate.mockResolvedValue({ ...oven, lastRepairDate: '2026-11-20' });
});
afterEach(async () => {
  await act(async () => tree.unmount());
  jest.clearAllMocks();
});

test('lists each equipment with its latest repair date in DD/MM/YYYY', async () => {
  await render();
  expect(texts()).toEqual(
    expect.arrayContaining(['Oven', 'Not recorded', 'Fridge', '15/11/2026']),
  );
});

test('records the latest repair date for the selected equipment', async () => {
  await render();
  await act(async () => tree.root.findByType(SelectField).props.onChange('1'));
  await act(async () => dateField().props.onChangeText('20/11/2026'));
  await save();
  expect(updateRepairDate).toHaveBeenCalledWith(1, '2026-11-20');
  expect(tree.root.findByType(Banner).props).toMatchObject({
    variant: 'success',
    message: 'Latest repair date for Oven saved as 20/11/2026.',
  });
  expect(dateField().props.value).toBe('');
  // Reloads so the list shows the new date
  expect(list).toHaveBeenCalledTimes(2);
});

test('does not save an invalid date', async () => {
  await render();
  await act(async () => dateField().props.onChangeText('31/02/2026'));
  await save();
  expect(updateRepairDate).not.toHaveBeenCalled();
  expect(dateField().props.error).toBeDefined();
});

test('validateRepairDate rejects malformed and future dates', () => {
  const tomorrow = new Date();
  tomorrow.setDate(tomorrow.getDate() + 1);
  const future = [
    String(tomorrow.getDate()).padStart(2, '0'),
    String(tomorrow.getMonth() + 1).padStart(2, '0'),
    tomorrow.getFullYear(),
  ].join('/');
  expect(validateRepairDate('15/11/2026')).toBeUndefined();
  expect(validateRepairDate('2026-11-15')).toBeDefined();
  expect(validateRepairDate(future)).toBe('Repair date cannot be in the future.');
});
