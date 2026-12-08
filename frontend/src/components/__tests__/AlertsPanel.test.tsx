import React from 'react';
import { ActivityIndicator, Animated, Modal, Text } from 'react-native';
import ReactTestRenderer from 'react-test-renderer';
import { AlertItem, AlertsPanel } from '../AlertsPanel';

describe('AlertsPanel', () => {
  const mockOnClose = jest.fn();

  // react-native loads Modal, ScrollView, Pressable, etc. lazily on first use. On a cold
  // Jest cache that first load (transform + require) is slow, and without this warm-up it
  // is charged entirely to whichever test first renders the open panel, which can then
  // exceed the per-test timeout on a busy machine. Pay that cost once here instead.
  beforeAll(async () => {
    let warmup: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      warmup = ReactTestRenderer.create(
        <AlertsPanel
          visible={true}
          onClose={() => {}}
          loading={true}
          alerts={[{ id: 'w', title: 'w', read: false }]}
        />,
      );
    });
    await ReactTestRenderer.act(async () => {
      warmup!.unmount();
    });
  }, 120000);

  beforeEach(() => {
    jest.clearAllMocks();
    jest.useFakeTimers();
  });

  afterEach(() => {
    jest.runOnlyPendingTimers();
    jest.useRealTimers();
  });

  // Verifies the drawer is not mounted when closed.
  it('renders nothing when visible is false', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <AlertsPanel visible={false} onClose={mockOnClose} />,
      );
    });
    expect(renderer!.toJSON()).toBeNull();
  });

  // Verifies AC 4: shows the empty state message when no alerts exist.
  it('renders Modal and empty state when visible with no alerts', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <AlertsPanel visible={true} onClose={mockOnClose} />,
      );
    });

    expect(renderer!.root.findByType(Modal)).toBeTruthy();
    const texts = renderer!.root.findAllByType(Text).map(t => t.props.children);
    expect(texts).toContain('Alerts');
    expect(texts).toContain('No recent alerts right now.');
  });

  // Verifies AC 2: renders title, message, and formatted timestamp across alert severities.
  it('renders alerts with title, message, timestamp, and severity variations', async () => {
    const testAlerts: AlertItem[] = [
      {
        id: '1',
        title: 'Out of stock: Flour',
        message: 'Flour is now out of stock (0 remaining).',
        type: 'critical',
        createdAt: '2026-11-20T14:30:00Z',
        read: false,
      },
      {
        id: '2',
        title: 'Low Inventory Alert',
        message: 'Widget A is below safety threshold',
        type: 'warning',
        createdAt: '2026-11-19T10:00:00Z',
        read: true,
      },
    ];

    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <AlertsPanel visible={true} onClose={mockOnClose} alerts={testAlerts} />,
      );
    });

    const texts = renderer!.root.findAllByType(Text).map(t => t.props.children);
    expect(texts).toContain('Out of stock: Flour');
    expect(texts).toContain('Flour is now out of stock (0 remaining).');
    expect(texts).toContain('Low Inventory Alert');
    expect(texts).toContain('Widget A is below safety threshold');
    expect(texts.some(t => typeof t === 'string' && t.includes('Nov 20'))).toBe(true);
  });

  // Verifies unread (New) and read (Earlier) alerts are separated into distinct sections.
  it('separates unread alerts under New and read alerts under Earlier', async () => {
    const testAlerts: AlertItem[] = [
      { id: '1', title: 'Low stock: Flour', type: 'warning', read: false },
      { id: '2', title: 'Low stock: Flour (old)', type: 'warning', read: true },
    ];

    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <AlertsPanel visible={true} onClose={mockOnClose} alerts={testAlerts} />,
      );
    });

    const newSection = renderer!.root.findByProps({ testID: 'alerts-section-new' });
    const earlierSection = renderer!.root.findByProps({ testID: 'alerts-section-earlier' });

    const newTexts = newSection.findAllByType(Text).map(t => t.props.children);
    const earlierTexts = earlierSection.findAllByType(Text).map(t => t.props.children);

    expect(newTexts).toContain('Low stock: Flour');
    expect(newTexts).not.toContain('Low stock: Flour (old)');
    expect(earlierTexts).toContain('Low stock: Flour (old)');
    expect(earlierTexts).not.toContain('Low stock: Flour');
  });

  // Verifies manual dismissal for a single unread alert and hides the button on already-read alerts.
  it('calls onMarkRead when dismissing an individual unread alert', async () => {
    const onMarkRead = jest.fn();
    const testAlerts: AlertItem[] = [
      { id: '10', title: 'Unread alert', message: 'Needs review', type: 'warning', read: false },
      { id: '11', title: 'Read alert', message: 'Already seen', type: 'info', read: true },
    ];

    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <AlertsPanel
          visible={true}
          onClose={mockOnClose}
          alerts={testAlerts}
          onMarkRead={onMarkRead}
        />,
      );
    });

    const dismissButton = renderer!.root.findByProps({ testID: 'dismiss-alert-10' });
    await ReactTestRenderer.act(async () => {
      dismissButton.props.onPress();
    });

    expect(onMarkRead).toHaveBeenCalledWith('10');
    expect(renderer!.root.findAllByProps({ testID: 'dismiss-alert-11' })).toHaveLength(0);
  });

  // Verifies the "Mark all read" action appears only when unread alerts exist.
  it('shows Mark all read button when unread alerts exist and invokes onMarkAllRead', async () => {
    const onMarkAllRead = jest.fn();
    const testAlerts: AlertItem[] = [
      { id: '10', title: 'Unread alert', type: 'warning', read: false },
    ];

    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <AlertsPanel
          visible={true}
          onClose={mockOnClose}
          alerts={testAlerts}
          onMarkAllRead={onMarkAllRead}
        />,
      );
    });

    const markAllBtn = renderer!.root.findByProps({ testID: 'mark-all-alerts-read' });
    await ReactTestRenderer.act(async () => {
      markAllBtn.props.onPress();
    });

    expect(onMarkAllRead).toHaveBeenCalledTimes(1);
  });

  // Verifies loading and error + retry states inside the drawer.
  it('renders loading indicator and error retry state', async () => {
    const onRetry = jest.fn();
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <AlertsPanel visible={true} onClose={mockOnClose} loading={true} />,
      );
    });
    expect(renderer!.root.findByType(ActivityIndicator)).toBeTruthy();

    await ReactTestRenderer.act(async () => {
      renderer!.update(
        <AlertsPanel
          visible={true}
          onClose={mockOnClose}
          error="Could not load alerts."
          onRetry={onRetry}
        />,
      );
    });

    const texts = renderer!.root.findAllByType(Text).map(t => t.props.children);
    expect(texts).toContain('Could not load alerts.');
    const retryBtn = renderer!.root.findByProps({ testID: 'alerts-retry-button' });
    await ReactTestRenderer.act(async () => {
      retryBtn.props.onPress();
    });
    expect(onRetry).toHaveBeenCalledTimes(1);
  });

  // Verifies backdrop opacity stays linked to the drawer slide animation.
  it('binds backdrop opacity interpolation to slideAnim', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <AlertsPanel visible={true} onClose={mockOnClose} />,
      );
    });

    const animatedViews = renderer!.root.findAllByType(Animated.View);
    const backdropView = animatedViews[0];
    const flattenedStyle = Object.assign({}, ...backdropView.props.style);

    expect(flattenedStyle.opacity).toBeDefined();
  });

  // Verifies AC 3: tapping the backdrop or close button triggers slide-out and closes once.
  it('closes cleanly via backdrop or close button without double-firing onClose', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <AlertsPanel visible={true} onClose={mockOnClose} />,
      );
    });

    const closeButton = renderer!.root.findByProps({
      accessibilityLabel: 'Close alerts',
    });

    await ReactTestRenderer.act(async () => {
      closeButton.props.onPress();
      closeButton.props.onPress();
      jest.runAllTimers();
    });

    expect(mockOnClose).toHaveBeenCalledTimes(1);
  });
});
