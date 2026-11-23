import React from 'react';
import { Alert, StyleSheet, Text, View } from 'react-native';
import ReactTestRenderer from 'react-test-renderer';
import * as ResponsiveModule from '../../../hooks/useResponsive';
import { HomeScreen } from '../HomeScreen';

const mockNavigate = jest.fn();
const mockGetUnreadCount = jest.fn();
const mockListAlerts = jest.fn();
const mockMarkAsRead = jest.fn();
const mockMarkAllAsRead = jest.fn();

jest.mock('../../../navigation/routes', () => ({
  useAppNavigation: () => ({
    navigate: mockNavigate,
    goBack: jest.fn(),
  }),
}));

jest.mock('../../../services/alertService', () => ({
  alertService: {
    getUnreadCount: (...args: unknown[]) => mockGetUnreadCount(...args),
    list: (...args: unknown[]) => mockListAlerts(...args),
    markAsRead: (...args: unknown[]) => mockMarkAsRead(...args),
    markAllAsRead: (...args: unknown[]) => mockMarkAllAsRead(...args),
  },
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
  const { Pressable, Text: RNText, View: RNView } = require('react-native');
  return {
    AlertsPanel: ({
      visible,
      alerts = [],
      onMarkRead,
      onMarkAllRead,
    }: {
      visible: boolean;
      alerts?: Array<{ id: string; title: string; read?: boolean }>;
      onMarkRead?: (id: string) => void;
      onMarkAllRead?: () => void;
    }) =>
      visible ? (
        <RNView>
          <RNText>Alerts</RNText>
          {alerts.map(a => (
            <RNView key={a.id}>
              <RNText>{a.title}</RNText>
              {!a.read && onMarkRead && (
                <Pressable
                  testID={`mock-dismiss-${a.id}`}
                  onPress={() => onMarkRead(a.id)}
                />
              )}
            </RNView>
          ))}
          {onMarkAllRead && (
            <Pressable testID="mock-mark-all" onPress={onMarkAllRead} />
          )}
        </RNView>
      ) : null,
  };
});

jest.setTimeout(15000);

describe('HomeScreen', () => {
  beforeAll(() => {
    jest.setTimeout(25000);
  });

  beforeEach(() => {
    jest.clearAllMocks();
    mockGetUnreadCount.mockResolvedValue(0);
    mockListAlerts.mockResolvedValue([]);
    mockMarkAsRead.mockResolvedValue(undefined);
    mockMarkAllAsRead.mockResolvedValue(undefined);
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

  // Checks that HomeScreen fetches live unread count and shows the pulsating bell dot.
  it('displays the unread bell indicator when backend reports unread alerts', async () => {
    mockGetUnreadCount.mockResolvedValue(2);

    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <HomeScreen autoFetch={true} initialLoading={false} />,
      );
    });

    expect(mockGetUnreadCount).toHaveBeenCalled();
    expect(
      renderer!.root.findByProps({ testID: 'home-alerts-unread-dot' }),
    ).toBeDefined();

    await ReactTestRenderer.act(async () => {
      renderer!.unmount();
    });
  });

  // Checks that opening the drawer loads live alerts and supports single & bulk dismissal.
  it('loads live alerts when drawer opens and updates state on manual dismissal', async () => {
    mockGetUnreadCount.mockResolvedValue(2);
    mockListAlerts.mockResolvedValue([
      {
        id: 10,
        category: 'INVENTORY',
        severity: 'WARNING',
        title: 'Low stock: Flour',
        message: 'Flour is down to 2 (minimum: 5).',
        referenceType: 'INVENTORY_ITEM',
        referenceId: 42,
        createdAt: '2026-11-22T18:00:00Z',
        read: false,
      },
      {
        id: 11,
        category: 'COMPLIANCE',
        severity: 'CRITICAL',
        title: 'Pending audit fix',
        message: 'Resolve finding #4.',
        referenceType: null,
        referenceId: null,
        createdAt: '2026-11-22T17:00:00Z',
        read: false,
      },
    ]);

    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <HomeScreen autoFetch={true} initialLoading={false} />,
      );
    });

    const alertsButton = renderer!.root.findByProps({ testID: 'home-alerts-button' });
    await ReactTestRenderer.act(async () => {
      alertsButton.props.onPress();
    });

    expect(mockListAlerts).toHaveBeenCalledTimes(1);
    const texts = renderer!.root.findAllByType(Text).map(t => t.props.children);
    expect(texts).toContain('Low stock: Flour');
    expect(texts).toContain('Pending audit fix');

    // Dismiss one alert individually
    const dismissOne = renderer!.root.findByProps({ testID: 'mock-dismiss-10' });
    await ReactTestRenderer.act(async () => {
      dismissOne.props.onPress();
    });
    expect(mockMarkAsRead).toHaveBeenCalledWith(10);

    // Dismiss all remaining alerts and confirm the bell dot disappears
    const markAll = renderer!.root.findByProps({ testID: 'mock-mark-all' });
    await ReactTestRenderer.act(async () => {
      markAll.props.onPress();
    });
    expect(mockMarkAllAsRead).toHaveBeenCalledTimes(1);
    expect(
      renderer!.root.findAllByProps({ testID: 'home-alerts-unread-dot' }),
    ).toHaveLength(0);

    await ReactTestRenderer.act(async () => {
      renderer!.unmount();
    });
  });

  it('uses a 2-column grid without maxWidth cap on phone viewports', async () => {
    jest
      .spyOn(ResponsiveModule, 'useResponsive')
      .mockReturnValue(ResponsiveModule.getResponsiveInfo(390, 844));

    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <HomeScreen autoFetch={false} initialLoading={false} />,
      );
    });

    const root = renderer!.root;
    // 6 modules across 2 columns on a phone should produce 3 rows.
    // Filter by View component type so ReactTestRenderer does not double-count host + wrapper fibers.
    const rows = root.findAll(
      node => node.type === View && node.props.testID === 'home-grid-row',
    );
    expect(rows).toHaveLength(3);

    const contentContainer = root.find(
      node => node.type === View && node.props.testID === 'home-content-container',
    );
    const contentStyle = StyleSheet.flatten(contentContainer.props.style);
    expect(contentStyle.maxWidth).toBeUndefined();
  });

  it('uses a 3-column grid and constrains content width on tablet viewports', async () => {
    jest
      .spyOn(ResponsiveModule, 'useResponsive')
      .mockReturnValue(ResponsiveModule.getResponsiveInfo(768, 1024));

    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <HomeScreen autoFetch={false} initialLoading={false} />,
      );
    });

    const root = renderer!.root;
    // 6 modules across 3 columns on a tablet should produce 2 balanced rows.
    const rows = root.findAll(
      node => node.type === View && node.props.testID === 'home-grid-row',
    );
    expect(rows).toHaveLength(2);

    const contentContainer = root.find(
      node => node.type === View && node.props.testID === 'home-content-container',
    );
    const contentStyle = StyleSheet.flatten(contentContainer.props.style);
    expect(contentStyle.maxWidth).toBe(ResponsiveModule.LAYOUT_LIMITS.contentMaxWidth);

    const headerInner = root.find(
      node => node.type === View && node.props.testID === 'home-header-inner',
    );
    const headerStyle = StyleSheet.flatten(headerInner.props.style);
    expect(headerStyle.maxWidth).toBe(ResponsiveModule.LAYOUT_LIMITS.contentMaxWidth);
  });
});
