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

  async function renderScreen() {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(<NotificationHistoryScreen />);
    });
    return renderer!;
  }

  const textsOf = (r: ReactTestRenderer.ReactTestRenderer) =>
    r.root.findAllByType(Text).map(t => [].concat(t.props.children).join(''));

  const chip = (r: ReactTestRenderer.ReactTestRenderer, title: string) =>
    r.root.find(n => n.props.title === title && typeof n.props.onPress === 'function');

  // Checks the date presets fill both inputs, query that window, and "All dates" clears it.
  it('applies date presets and resets with All dates', async () => {
    jest.useFakeTimers({ now: new Date('2026-11-22T10:00:00Z'), doNotFake: ['nextTick', 'setImmediate'] });
    try {
      const r = await renderScreen();
      mockListAlerts.mockClear();
      await ReactTestRenderer.act(async () => chip(r, 'Last 7 days').props.onPress());
      expect(mockListAlerts).toHaveBeenLastCalledWith(
        expect.objectContaining({ from: '2026-11-15', to: '2026-11-22' }),
        expect.any(Object),
      );
      expect(r.root.findByProps({ testID: 'filter-from-date' }).props.value).toBe('2026-11-15');
      expect(r.root.findByProps({ testID: 'filter-to-date' }).props.value).toBe('2026-11-22');
      expect(chip(r, 'Last 7 days').props.selected).toBe(true);

      await ReactTestRenderer.act(async () => chip(r, 'Last 30 days').props.onPress());
      expect(mockListAlerts).toHaveBeenLastCalledWith(
        expect.objectContaining({ from: '2026-10-23', to: '2026-11-22' }),
        expect.any(Object),
      );

      await ReactTestRenderer.act(async () => chip(r, 'All dates').props.onPress());
      expect(mockListAlerts).toHaveBeenLastCalledWith(
        expect.objectContaining({ from: undefined, to: undefined }),
        expect.any(Object),
      );
      expect(r.root.findByProps({ testID: 'filter-from-date' }).props.value).toBe('');
      expect(chip(r, 'All dates').props.selected).toBe(true);
    } finally {
      jest.useRealTimers();
    }
  });

  // Checks invalid custom dates show a validation message and do not re-query.
  it('validates custom date format and order', async () => {
    const r = await renderScreen();
    const from = r.root.findByProps({ testID: 'filter-from-date' });
    const to = r.root.findByProps({ testID: 'filter-to-date' });
    const apply = r.root.findByProps({ testID: 'apply-date-filter' });
    mockListAlerts.mockClear();

    await ReactTestRenderer.act(async () => from.props.onChangeText('11/01/2026'));
    await ReactTestRenderer.act(async () => apply.props.onPress());
    expect(textsOf(r)).toContain('From date must be YYYY-MM-DD.');

    await ReactTestRenderer.act(async () => {
      from.props.onChangeText('');
      to.props.onChangeText('bad');
    });
    await ReactTestRenderer.act(async () => apply.props.onPress());
    expect(textsOf(r)).toContain('To date must be YYYY-MM-DD.');

    await ReactTestRenderer.act(async () => {
      from.props.onChangeText('2026-11-20');
      to.props.onChangeText('2026-11-01');
    });
    await ReactTestRenderer.act(async () => apply.props.onPress());
    expect(textsOf(r)).toContain('From date cannot be after To date.');
    expect(mockListAlerts).not.toHaveBeenCalled();

    // A valid range clears the error and marks the range as custom (no preset chip selected).
    await ReactTestRenderer.act(async () => to.props.onChangeText('2026-11-25'));
    await ReactTestRenderer.act(async () => apply.props.onPress());
    expect(textsOf(r)).not.toContain('From date cannot be after To date.');
    expect(chip(r, 'All dates').props.selected).toBe(false);

    // Applying blank inputs falls back to "All dates".
    await ReactTestRenderer.act(async () => {
      from.props.onChangeText(' ');
      to.props.onChangeText('');
    });
    await ReactTestRenderer.act(async () => apply.props.onPress());
    expect(chip(r, 'All dates').props.selected).toBe(true);
    expect(mockListAlerts).toHaveBeenLastCalledWith(
      expect.objectContaining({ from: undefined, to: undefined }),
      expect.any(Object),
    );
  });

  // Checks tapping a selected product chip again clears the category filter.
  it('toggles a product type chip off when tapped twice', async () => {
    const r = await renderScreen();
    const baking = () => r.root.findByProps({ testID: 'product-type-chip-1' });
    await ReactTestRenderer.act(async () => baking().props.onPress());
    await ReactTestRenderer.act(async () => baking().props.onPress());
    expect(mockListAlerts).toHaveBeenLastCalledWith(
      expect.objectContaining({ inventoryCategoryId: undefined }),
      expect.any(Object),
    );
    await ReactTestRenderer.act(async () => baking().props.onPress());
    await ReactTestRenderer.act(async () => chip(r, 'All products').props.onPress());
    expect(mockListAlerts).toHaveBeenLastCalledWith(
      expect.objectContaining({ inventoryCategoryId: undefined }),
      expect.any(Object),
    );
  });

  // Checks unread alerts can be marked read individually and all at once.
  it('marks single and all alerts as read', async () => {
    mockListAlerts.mockResolvedValue([
      { id: 1, category: 'INVENTORY', severity: 'CRITICAL', title: 'Out: Eggs', message: 'm', createdAt: '2026-11-10T12:00:00Z', read: false },
      { id: 2, category: 'INVENTORY', severity: 'INFO', title: 'Info: Milk', message: 'm', createdAt: '2026-11-10T12:00:00Z', read: false },
    ]);
    const r = await renderScreen();
    expect(textsOf(r)).toContain('NEW (2)');

    const markOne = r.root.findAll(
      n => n.props.accessibilityRole === 'button' && typeof n.props.onPress === 'function' &&
        n.findAllByType(Text).some(t => t.props.children === 'Mark read'),
    )[0];
    await ReactTestRenderer.act(async () => markOne.props.onPress());
    expect(mockMarkAsRead).toHaveBeenCalledWith(1);
    expect(textsOf(r)).toContain('NEW (1)');
    expect(textsOf(r)).toContain('EARLIER');

    await ReactTestRenderer.act(async () =>
      r.root.findByProps({ testID: 'history-mark-all-read' }).props.onPress(),
    );
    expect(mockMarkAllAsRead).toHaveBeenCalled();
    expect(textsOf(r).some(t => t.startsWith('NEW'))).toBe(false);
  });

  // Checks load and mark-read failures surface as an error banner.
  it('shows errors from loading and marking read', async () => {
    mockListAlerts.mockRejectedValueOnce(new Error('Server down'));
    const r = await renderScreen();
    expect(textsOf(r)).toContain('Server down');

    mockListAlerts.mockResolvedValue([
      { id: 3, category: 'INVENTORY', severity: 'WARNING', title: 'Low: Salt', message: 'm', createdAt: '2026-11-10T12:00:00Z', read: false },
    ]);
    mockMarkAllAsRead.mockRejectedValueOnce(new Error('Mark all failed'));
    await ReactTestRenderer.act(async () => chip(r, 'Last 7 days').props.onPress());
    expect(textsOf(r)).not.toContain('Server down');
    await ReactTestRenderer.act(async () =>
      r.root.findByProps({ testID: 'history-mark-all-read' }).props.onPress(),
    );
    expect(textsOf(r)).toContain('Mark all failed');

    mockListAlerts.mockResolvedValue([]);
    await ReactTestRenderer.act(async () => chip(r, 'Last 30 days').props.onPress());
    expect(textsOf(r)).toContain('No notifications match these filters.');
  });
});
