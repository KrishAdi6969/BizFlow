import React from 'react';
import { Text, TextInput } from 'react-native';
import ReactTestRenderer from 'react-test-renderer';
import { Button } from '../../../components/Button';
import { createCategory, fetchCategories, SessionExpiredError } from '../../../services/inventoryService';
import { Categories } from '../Categories';

const mockSignOut = jest.fn();
jest.mock('@react-navigation/native', () => ({
  useNavigation: () => ({ goBack: jest.fn() }),
}));
jest.mock('../../../context/AuthContext', () => ({
  useAuth: () => ({ token: 'token', businessId: '7', signOut: mockSignOut }),
}));
jest.mock('../../../services/inventoryService', () => ({
  ...jest.requireActual('../../../services/inventoryService'),
  createCategory: jest.fn(),
  fetchCategories: jest.fn(),
}));

const list = jest.mocked(fetchCategories);
const create = jest.mocked(createCategory);
const auth = { token: 'token', businessId: 7 };
let renderer: ReactTestRenderer.ReactTestRenderer | undefined;

async function render() {
  await ReactTestRenderer.act(async () => {
    renderer = ReactTestRenderer.create(<Categories />);
  });
}

async function enter(value: string) {
  await ReactTestRenderer.act(async () => {
    renderer!.root.findByType(TextInput).props.onChangeText(value);
  });
}

async function submit() {
  await ReactTestRenderer.act(async () => {
    await renderer!.root.findByType(Button).props.onPress();
  });
}

const text = () => renderer!.root.findAllByType(Text).map(node => node.props.children);

beforeEach(() => {
  jest.resetAllMocks();
  list.mockResolvedValue([{ id: 1, name: 'Produce' }]);
});

afterEach(async () => {
  await ReactTestRenderer.act(async () => renderer?.unmount());
  renderer = undefined;
});

test('loads categories and inserts a trimmed saved category in alphabetical order', async () => {
  create.mockResolvedValue({ id: 2, name: 'Baking' });
  await render();
  expect(list).toHaveBeenCalledWith(auth);
  await enter('  Baking  ');
  await submit();
  expect(create).toHaveBeenCalledWith(auth, 'Baking');
  expect(text().filter(value => value === 'Baking' || value === 'Produce'))
    .toEqual(['Baking', 'Produce']);
  expect(text()).toContain('"Baking" added.');
  expect(renderer!.root.findByType(TextInput).props.value).toBe('');
});

test.each([
  ['   ', 'Category name is required'],
  ['a'.repeat(101), 'Category name must be at most 100 characters'],
  [' pRoDuCe ', 'A category with this name already exists'],
])('blocks invalid category names', async (name, message) => {
  await render();
  await enter(name);
  await submit();
  expect(text()).toContain(message);
  expect(create).not.toHaveBeenCalled();
});

test('shows the empty list and preserves the name after a failed save', async () => {
  list.mockResolvedValue([]);
  create.mockRejectedValue(new Error('Could not reach the server.'));
  await render();
  expect(text()).toContain('No categories yet. Add your first one above.');
  await enter('Baking');
  await submit();
  expect(text()).toContain('Could not reach the server.');
  expect(renderer!.root.findByType(TextInput).props.value).toBe('Baking');
  expect(renderer!.root.findByType(Button).props.loading).toBe(false);
});

test('signs out when the category request reports an expired session', async () => {
  const error = new SessionExpiredError();
  list.mockRejectedValue(error);
  await render();
  expect(text()).toContain(error.message);
  expect(mockSignOut).toHaveBeenCalledTimes(1);
});
