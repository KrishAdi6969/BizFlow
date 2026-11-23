import React from 'react';
import { Text } from 'react-native';
import ReactTestRenderer from 'react-test-renderer';
import { NotificationHistoryScreen } from '../NotificationHistoryScreen';

const mockListAlerts = jest.fn();
const mockMarkAsRead = jest.fn();
const mockMarkAllAsRead = jest.fn();
const mockFetchCategories = jest.fn();

jest.mock('@react-navigation/native', () => ({
  useNavigation: () => ({
    goBack: jest.fn(),
    navigate: jest.fn(),
  }),
}));

jest.mock('../../../context/AuthContext', () => ({
  useAuth: () => ({
    token: 'test-token',
    businessId: '7',
    isSignedIn: true,
  }),
}));

jest.mock('../../../services/alertService', () => ({
  alertService: {
    list: (...args: unknown[]) => mockListAlerts(...args),
    markAsRead: (...args: unknown[]) => mockMarkAsRead(...args),
    markAllAsRead: (...args: unknown[]) => mockMarkAllAsRead(...args),
  },
}));

jest.mock('../../../services/inventoryService', () => ({
  fetchCategories: (...args: unknown[]) => mockFetchCategories(...args),
}));

describe('NotificationHistoryScreen', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    mockFetchCategories.mockResolvedValue([
      { id: 1, name: 'Baking' },
      { id: 2, name: 'Dairy' },
    ]);
    mockListAlerts.mockResolvedValue([
      {
        id: 10,
        category: 'INVENTORY',
        severity: 'WARNING',
        title: 'Low stock: Flour',
        message: 'Flour is down to 3 (minimum: 5).',
        referenceType: 'INVENTORY_ITEM',
        referenceId: 42,
        createdAt: '2026-11-10T12:00:00Z',
        read: true,
      },
    ]);
    mockMarkAsRead.mockResolvedValue(undefined);
    mockMarkAllAsRead.mockResolvedValue(undefined);
  });

  // Checks that full notification history and product-type filter chips load on mount.
  it('loads full alert history and product type categories', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(<NotificationHistoryScreen />);
    });

    expect(mockListAlerts).toHaveBeenCalledWith(
      expect.objectContaining({ size: 100 }),
      expect.any(Object),
    );
    expect(mockFetchCategories).toHaveBeenCalledWith({ token: 'test-token', businessId: 7 });

    const texts = renderer!.root.findAllByType(Text).map(t => t.props.children);
    expect(texts).toContain('Notifications');
    expect(texts).toContain('Low stock: Flour');
    expect(texts).toContain('Baking');
    expect(texts).toContain('Dairy');
  });

  // Checks that selecting a product type chip re-queries alertService with inventoryCategoryId.
  it('filters alerts by product type when a category chip is selected', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(<NotificationHistoryScreen />);
    });

    mockListAlerts.mockClear();
    const bakingChip = renderer!.root.findByProps({ testID: 'product-type-chip-1' });
    await ReactTestRenderer.act(async () => {
      bakingChip.props.onPress();
    });

    expect(mockListAlerts).toHaveBeenCalledWith(
      expect.objectContaining({ inventoryCategoryId: 1 }),
      expect.any(Object),
    );
  });

  // Checks that applying a From / To date range forwards from and to query parameters.
  it('filters alerts by custom From and To date range', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(<NotificationHistoryScreen />);
    });

    mockListAlerts.mockClear();
    const fromInput = renderer!.root.findByProps({ testID: 'filter-from-date' });
    const toInput = renderer!.root.findByProps({ testID: 'filter-to-date' });
    const applyBtn = renderer!.root.findByProps({ testID: 'apply-date-filter' });

    await ReactTestRenderer.act(async () => {
      fromInput.props.onChangeText('2026-11-01');
      toInput.props.onChangeText('2026-11-22');
    });
    await ReactTestRenderer.act(async () => {
      applyBtn.props.onPress();
    });

    expect(mockListAlerts).toHaveBeenCalledWith(
      expect.objectContaining({ from: '2026-11-01', to: '2026-11-22' }),
      expect.any(Object),
    );
  });
});
