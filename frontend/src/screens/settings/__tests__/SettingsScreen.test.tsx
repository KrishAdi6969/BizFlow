import React from 'react';
import { Text } from 'react-native';
import ReactTestRenderer from 'react-test-renderer';
import { ListOption } from '../../../components';
import { SettingsScreen } from '../SettingsScreen';

const mockNavigate = jest.fn();
const mockGoBack = jest.fn();
const mockSignOut = jest.fn();

jest.mock('@react-navigation/native', () => ({
  useNavigation: () => ({
    goBack: mockGoBack,
    navigate: mockNavigate,
  }),
}));

jest.mock('../../../navigation/routes', () => ({
  useAppNavigation: () => ({
    navigate: mockNavigate,
    goBack: mockGoBack,
  }),
}));

jest.mock('../../../context/AuthContext', () => ({
  useAuth: () => ({
    signOut: mockSignOut,
    user: {
      id: '1',
      fullName: 'Alice Smith',
      email: 'alice@example.com',
      role: 'MANAGER',
    },
    isSignedIn: true,
  }),
}));

describe('SettingsScreen', () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  it('renders all settings options and footer note', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(<SettingsScreen />);
    });

    const root = renderer!.root;
    const texts = root.findAllByType(Text).map(t => t.props.children);

    expect(texts).toContain('Settings');
    expect(texts).toContain('Account details');
    expect(texts).toContain('Change password');
    expect(texts).toContain('Notifications');
    expect(texts).toContain('Log out');
    expect(texts).toContain(
      'Account destinations will connect as backend endpoints are wired.',
    );
  });

  it('navigates to Profile screen when Account details is clicked', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(<SettingsScreen />);
    });

    const root = renderer!.root;
    const accountOption = root
      .findAllByType(ListOption)
      .find(o => o.props.title === 'Account details');

    expect(accountOption).toBeDefined();

    await ReactTestRenderer.act(async () => {
      accountOption!.props.onPress();
    });

    expect(mockNavigate).toHaveBeenCalledWith('Profile');
  });

  it('calls signOut when Log out option is clicked', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(<SettingsScreen />);
    });

    const root = renderer!.root;
    const logoutOption = root
      .findAllByType(ListOption)
      .find(o => o.props.title === 'Log out');

    expect(logoutOption).toBeDefined();

    await ReactTestRenderer.act(async () => {
      logoutOption!.props.onPress();
    });

    expect(mockSignOut).toHaveBeenCalled();
  });
});
