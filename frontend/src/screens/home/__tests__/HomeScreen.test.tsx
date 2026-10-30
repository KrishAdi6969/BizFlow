import React from 'react';
import { Alert, Text } from 'react-native';
import ReactTestRenderer from 'react-test-renderer';
import { HomeScreen } from '../HomeScreen';

const mockNavigate = jest.fn();

jest.mock('../../../navigation/routes', () => ({
  useAppNavigation: () => ({
    navigate: mockNavigate,
    goBack: jest.fn(),
  }),
}));

jest.mock('../../../context/AuthContext', () => ({
  useAuth: () => ({
    user: {
      id: '1',
      fullName: 'Alice Smith',
      email: 'alice@example.com',
      role: 'BUSINESS_OWNER',
      companyName: 'BizFlow Enterprise',
    },
    token: 'test-token',
    businessId: '1',
    isSignedIn: true,
  }),
}));

jest.mock('../../../services/homeService', () => ({
  homeService: {
    fetchSummary: jest.fn().mockResolvedValue({
      companyName: 'BizFlow Enterprise',
      unreadAlertsCount: 1,
      activeModules: ['Inventory', 'Analysis', 'Audit', 'Expenses'],
    }),
  },
}));

jest.mock('../../../components/AlertsPanel', () => {
  const { Text: RNText } = require('react-native');
  return {
    AlertsPanel: ({ visible }: { visible: boolean }) =>
      visible ? <RNText>Alerts</RNText> : null,
  };
});

jest.setTimeout(15000);

describe('HomeScreen', () => {
  beforeAll(() => {
    jest.setTimeout(25000);
  });

  beforeEach(() => {
    jest.clearAllMocks();
    jest.spyOn(Alert, 'alert').mockImplementation(() => {});
  });

  afterEach(() => {
    jest.restoreAllMocks();
  });

  it('renders all module cards', async () => {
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
    expect(texts).toContain('Equipment');
    expect(texts).toContain('Access Denied');

    expect(root.findByProps({ testID: 'inventory-module-card' })).toBeDefined();
    expect(root.findByProps({ testID: 'analysis-module-card' })).toBeDefined();
    expect(root.findByProps({ testID: 'audit-module-card' })).toBeDefined();
    expect(root.findByProps({ testID: 'expenses-module-card' })).toBeDefined();
    expect(root.findByProps({ testID: 'equipment-module-card' })).toBeDefined();
    expect(root.findByProps({ testID: 'access-denied-module-card' })).toBeDefined();

    expect(root.findByProps({ testID: 'lucide-icon-Package' })).toBeDefined();
    expect(root.findByProps({ testID: 'lucide-icon-TrendingUp' })).toBeDefined();
    expect(root.findByProps({ testID: 'lucide-icon-ClipboardCheck' })).toBeDefined();
    expect(root.findByProps({ testID: 'lucide-icon-CreditCard' })).toBeDefined();
    expect(root.findByProps({ testID: 'lucide-icon-Wrench' })).toBeDefined();
    expect(root.findByProps({ testID: 'lucide-icon-Lock' })).toBeDefined();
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

  it('navigates to Analysis screen when Analysis card is pressed', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <HomeScreen autoFetch={false} initialLoading={false} />,
      );
    });

    const root = renderer!.root;
    const analysisCard = root.findByProps({ testID: 'analysis-module-card' });

    await ReactTestRenderer.act(async () => {
      analysisCard.props.onPress();
    });

    expect(mockNavigate).toHaveBeenCalledWith('Analysis');
  });

  it('navigates to Audit screen when Audit card is pressed', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <HomeScreen autoFetch={false} initialLoading={false} />,
      );
    });

    const root = renderer!.root;
    const auditCard = root.findByProps({ testID: 'audit-module-card' });

    await ReactTestRenderer.act(async () => {
      auditCard.props.onPress();
    });

    expect(mockNavigate).toHaveBeenCalledWith('Audit');
  });

  it('navigates to Equipment screen when Equipment card is pressed', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <HomeScreen autoFetch={false} initialLoading={false} />,
      );
    });

    const root = renderer!.root;
    const equipmentCard = root.findByProps({ testID: 'equipment-module-card' });

    await ReactTestRenderer.act(async () => {
      equipmentCard.props.onPress();
    });

    expect(mockNavigate).toHaveBeenCalledWith('Equipment');
  });

  it('navigates to Expenses access denied preview when Access Denied card is pressed', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <HomeScreen autoFetch={false} initialLoading={false} />,
      );
    });

    const root = renderer!.root;
    const accessDeniedCard = root.findByProps({
      testID: 'access-denied-module-card',
    });

    await ReactTestRenderer.act(async () => {
      accessDeniedCard.props.onPress();
    });

    expect(mockNavigate).toHaveBeenCalledWith('Expenses', {
      previewDenied: true,
    });
  });

  it('renders user dynamic initial and navigates to Profile screen when pressed', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <HomeScreen autoFetch={false} initialLoading={false} />,
      );
    });

    const root = renderer!.root;
    const profileButton = root.findByProps({ testID: 'home-profile-button' });
    const profileTexts = profileButton.findAllByType(Text).map(t => t.props.children);
    expect(profileTexts).toContain('A');

    await ReactTestRenderer.act(async () => {
      profileButton.props.onPress();
    });

    expect(mockNavigate).toHaveBeenCalledWith('Profile');
  });

  it('navigates to Settings screen when settings button is pressed', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <HomeScreen autoFetch={false} initialLoading={false} />,
      );
    });

    const root = renderer!.root;
    const settingsButton = root.findByProps({ testID: 'home-settings-button' });
    expect(settingsButton.findByProps({ testID: 'lucide-icon-Settings' })).toBeDefined();

    await ReactTestRenderer.act(async () => {
      settingsButton.props.onPress();
    });

    expect(mockNavigate).toHaveBeenCalledWith('Settings');
  });

  it('opens alerts drawer when alert button is pressed', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <HomeScreen autoFetch={false} initialLoading={false} />,
      );
    });

    const root = renderer!.root;
    const alertsButton = root.findByProps({ testID: 'home-alerts-button' });
    expect(alertsButton.findByProps({ testID: 'lucide-icon-Bell' })).toBeDefined();

    await ReactTestRenderer.act(async () => {
      alertsButton.props.onPress();
    });

    const alertsTitle = root
      .findAllByType(Text)
      .find(t => t.props.children === 'Alerts');
    expect(alertsTitle).toBeDefined();
  });
});
