import React from 'react';
import { Alert, Text } from 'react-native';
import ReactTestRenderer from 'react-test-renderer';
import { HomeScreen } from '../HomeScreen';

const mockNavigate = jest.fn();
const mockSignOut = jest.fn();

jest.mock('../../../navigation/routes', () => ({
  useAppNavigation: () => ({
    navigate: mockNavigate,
    goBack: jest.fn(),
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

describe('HomeScreen', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    jest.spyOn(Alert, 'alert').mockImplementation(() => {});
  });

  afterEach(() => {
    jest.restoreAllMocks();
  });

  it('renders all 4 module cards', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <HomeScreen autoFetch={false} initialLoading={false} />,
      );
    });

    const root = renderer!.root;
    const cards = root.findAllByType(Text);
    const texts = cards.map(c => c.props.children);

    expect(texts).toContain('Inventory');
    expect(texts).toContain('Analysis');
    expect(texts).toContain('Audit');
    expect(texts).toContain('Expenses');
  });

  it('renders loading variation when waiting for backend results', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <HomeScreen autoFetch={false} initialLoading={true} />,
      );
    });

    const root = renderer!.root;
    const loadingView = root.findByProps({ testID: 'home-loading-indicator' });
    expect(loadingView).toBeTruthy();

    const texts = root.findAllByType(Text).map(t => t.props.children);
    expect(texts).toContain('Loading...');
  });

  it('renders "Tap a card to open its section." when not loading', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <HomeScreen autoFetch={false} initialLoading={false} />,
      );
    });

    const root = renderer!.root;
    const texts = root.findAllByType(Text).map(t => t.props.children);
    expect(texts).toContain('Tap a card to open its section.');
  });

  it('navigates to Expenses screen when Expenses card is pressed', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <HomeScreen autoFetch={false} initialLoading={false} />,
      );
    });

    const root = renderer!.root;
    const expensesCard = root.findByProps({ testID: 'expenses-module-card' });

    await ReactTestRenderer.act(async () => {
      expensesCard.props.onPress();
    });

    expect(mockNavigate).toHaveBeenCalledWith('Expenses');
  });

  it('navigates to InventoryList screen when Inventory card is pressed', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <HomeScreen autoFetch={false} initialLoading={false} />,
      );
    });

    const root = renderer!.root;
    const inventoryCard = root.findByProps({ testID: 'inventory-module-card' });

    await ReactTestRenderer.act(async () => {
      inventoryCard.props.onPress();
    });

    expect(mockNavigate).toHaveBeenCalledWith('InventoryList');
  });

  it('prompts user account options when profile button U is pressed', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <HomeScreen autoFetch={false} initialLoading={false} />,
      );
    });

    const root = renderer!.root;
    const profileButton = root.findByProps({ testID: 'home-profile-button' });

    await ReactTestRenderer.act(async () => {
      profileButton.props.onPress();
    });

    expect(Alert.alert).toHaveBeenCalledWith(
      'Account',
      expect.stringContaining('Alice Smith'),
      expect.any(Array),
    );
  });
});
