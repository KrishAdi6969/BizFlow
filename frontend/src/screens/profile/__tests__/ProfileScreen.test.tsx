import React from 'react';
import { Text } from 'react-native';
import ReactTestRenderer from 'react-test-renderer';
import { Button, TextField } from '../../../components';
import { ProfileScreen } from '../ProfileScreen';

const mockUpdateUser = jest.fn();
const mockGoBack = jest.fn();

jest.mock('@react-navigation/native', () => ({
  useNavigation: () => ({
    goBack: mockGoBack,
    navigate: jest.fn(),
  }),
}));

const mockUser = {
  id: '1',
  fullName: 'Alice Smith',
  email: 'alice@example.com',
  role: 'MANAGER' as const,
  companyName: 'Acme Corp',
};

jest.mock('../../../context/AuthContext', () => ({
  useAuth: () => ({
    user: mockUser,
    updateUser: mockUpdateUser,
    signOut: jest.fn(),
    isSignedIn: true,
  }),
}));

describe('ProfileScreen', () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  it('renders user details and profile picture placeholder', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(<ProfileScreen />);
    });

    const root = renderer!.root;
    const texts = root.findAllByType(Text).map(t => t.props.children);

    expect(texts).toContain('Alice Smith');
    expect(texts).toContain('alice@example.com');
    expect(texts).toContain('Acme Corp');
    expect(texts).toContain('MANAGER');
    expect(texts).toContain('Photo');
  });

  it('switches to edit mode and updates user profile on save', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(<ProfileScreen />);
    });

    const root = renderer!.root;
    const editBtn = root
      .findAllByType(Button)
      .find(b => b.props.title === 'Edit profile');

    expect(editBtn).toBeDefined();

    await ReactTestRenderer.act(async () => {
      editBtn!.props.onPress();
    });

    const textFields = root.findAllByType(TextField);
    const nameInput = textFields.find(f => f.props.label === 'Name');
    const emailInput = textFields.find(f => f.props.label === 'Email');

    expect(nameInput).toBeDefined();
    expect(emailInput).toBeDefined();

    await ReactTestRenderer.act(async () => {
      nameInput!.props.onChangeText('Alice Johnson');
      emailInput!.props.onChangeText('alice.johnson@example.com');
    });

    const saveBtn = root
      .findAllByType(Button)
      .find(b => b.props.title === 'Save changes');

    await ReactTestRenderer.act(async () => {
      saveBtn!.props.onPress();
    });

    expect(mockUpdateUser).toHaveBeenCalledWith({
      fullName: 'Alice Johnson',
      email: 'alice.johnson@example.com',
    });
  });
});
