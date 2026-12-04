jest.mock('../../../components/Banner', () => ({
  Banner: require('../../../components').Banner,
}));
jest.mock('../../../components/Button', () => ({
  Button: require('../../../components').Button,
}));
import React from 'react';
import { ScrollView, StyleSheet, View } from 'react-native';
import Renderer, { act } from 'react-test-renderer';
import { Banner, Button, Screen, TextField } from '../../../components';
import * as ResponsiveModule from '../../../hooks/useResponsive';
import { equipmentService } from '../../../services/equipmentService';
import { EquipmentScreen } from '../EquipmentScreen';

jest.mock('../../../context/AuthContext', () => ({
  useAuth: () => ({ token: 'token', businessId: '7' }),
}));
jest.mock('@react-navigation/native', () => ({ useIsFocused: () => true }));
jest.mock('../../../components', () => ({
  Screen: ({ children }: { children: React.ReactNode }) => children,
  TextField: () => null,
  Button: () => null,
  Banner: () => null,
}));
jest.mock('../../../services/equipmentService', () => ({
  equipmentService: { list: jest.fn(), create: jest.fn() },
}));
const list = jest.mocked(equipmentService.list);
const create = jest.mocked(equipmentService.create);
let tree: Renderer.ReactTestRenderer;
async function render() {
  await act(async () => {
    tree = Renderer.create(<EquipmentScreen />);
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
beforeEach(() => {
  jest.clearAllMocks();
  list.mockResolvedValue([]);
});
afterEach(async () => {
  await act(async () => tree?.unmount());
});

test('retries a failed equipment load', async () => {
  list.mockRejectedValueOnce(new Error('Offline'));
  await render();
  expect(tree.root.findByType(Banner).props.message).toBe('Offline');
  await press('Retry');
  expect(list).toHaveBeenCalledTimes(2);
  expect(tree.root.findAllByType(TextField)).toHaveLength(3);
});

test('retains failed save inputs and refreshes the server list after successful save', async () => {
  const equipment = { id: 1, name: 'Oven', company: 'Acme', cost: 120 };
  create
    .mockRejectedValueOnce(new Error('Server unavailable'))
    .mockResolvedValueOnce(equipment);
  await render();
  await fill('Name', ' Oven ');
  await fill('Company', 'Acme');
  await fill('Cost', '120.00');
  await press('Save equipment');
  expect(tree.root.findByType(Banner).props.message).toBe('Server unavailable');
  expect(tree.root.findAllByType(TextField)[0].props.value).toBe(' Oven ');
  list.mockResolvedValueOnce([equipment]);
  await press('Save equipment');
  expect(create).toHaveBeenLastCalledWith({
    name: 'Oven',
    company: 'Acme',
    cost: 120,
  });
  expect(list).toHaveBeenCalledTimes(2);
  expect(
    tree.root.findAllByType(TextField).every(field => field.props.value === ''),
  ).toBe(true);
  expect(JSON.stringify(tree.toJSON())).toContain('120.00');
});

test('rejects missing and oversized fields before saving', async () => {
  await render();
  await fill('Name', 'x'.repeat(51));
  await fill('Cost', '0');
  await press('Save equipment');
  expect(create).not.toHaveBeenCalled();
  expect(
    tree.root.findAllByType(TextField).every(field => field.props.error),
  ).toBe(true);
});

test('uses a 2-pane form + single-column list layout on tablets and stacks on phones', async () => {
  const sampleEquipment = [
    { id: 1, name: 'Oven', company: 'Acme', cost: 1200 },
    { id: 2, name: 'Mixer', company: 'Hobart', cost: 850 },
    { id: 3, name: 'Fridge', company: 'True', cost: 2100 },
  ];
  list.mockResolvedValue(sampleEquipment);

  // Phone viewport: form and single-column list stack vertically.
  const responsiveSpy = jest
    .spyOn(ResponsiveModule, 'useResponsive')
    .mockReturnValue(ResponsiveModule.getResponsiveInfo(390, 844));
  await render();
  const phoneItems = tree.root.findAll(
    node => node.type === View && node.props.testID === 'equipment-list-item',
  );
  expect(phoneItems).toHaveLength(3);
  const phoneLayout = tree.root.find(
    node => node.type === View && node.props.testID === 'equipment-content-layout',
  );
  expect(StyleSheet.flatten(phoneLayout.props.style).flexDirection).not.toBe('row');
  await act(async () => tree.unmount());

  // Tablet viewport: form sits beside an independently scrollable single-column equipment list.
  responsiveSpy.mockReturnValue(ResponsiveModule.getResponsiveInfo(768, 1024));
  await render();
  expect(tree.root.findByType(Screen).props.scroll).toBe(false);
  expect(
    tree.root.find(
      node => node.type === ScrollView && node.props.testID === 'equipment-list-scroll',
    ),
  ).toBeDefined();
  const tabletItems = tree.root.findAll(
    node => node.type === View && node.props.testID === 'equipment-list-item',
  );
  expect(tabletItems).toHaveLength(3);
  const tabletLayout = tree.root.find(
    node => node.type === View && node.props.testID === 'equipment-content-layout',
  );
  expect(StyleSheet.flatten(tabletLayout.props.style).flexDirection).toBe('row');
  responsiveSpy.mockRestore();
});
