import React from 'react';
import { Animated, Modal, Text } from 'react-native';
import ReactTestRenderer from 'react-test-renderer';
import { AlertItem, AlertsPanel } from '../AlertsPanel';

describe('AlertsPanel', () => {
  const mockOnClose = jest.fn();

  beforeEach(() => {
    jest.clearAllMocks();
    jest.useFakeTimers();
  });

  afterEach(() => {
    jest.runOnlyPendingTimers();
    jest.useRealTimers();
  });

  it('renders nothing when visible is false', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <AlertsPanel visible={false} onClose={mockOnClose} />,
      );
    });
    expect(renderer!.toJSON()).toBeNull();
  });

  it('renders Modal and panel content when visible is true', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <AlertsPanel visible={true} onClose={mockOnClose} />,
      );
    });

    const modal = renderer!.root.findByType(Modal);
    expect(modal).toBeTruthy();

    const title = renderer!.root
      .findAllByType(Text)
      .find(t => t.props.children === 'Alerts');
    expect(title).toBeDefined();

    const emptyText = renderer!.root
      .findAllByType(Text)
      .find(t => t.props.children === 'No alerts right now.');
    expect(emptyText).toBeDefined();
  });

  it('renders list of alerts including warning and info variations', async () => {
    const testAlerts: AlertItem[] = [
      {
        id: '1',
        title: 'Low Inventory Alert',
        message: 'Widget A is below safety threshold',
        type: 'warning',
      },
      {
        id: '2',
        title: 'System Info',
        message: 'Sync completed at 10:00 AM',
        type: 'info',
      },
    ];

    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <AlertsPanel visible={true} onClose={mockOnClose} alerts={testAlerts} />,
      );
    });

    const texts = renderer!.root.findAllByType(Text).map(t => t.props.children);
    expect(texts).toContain('Low Inventory Alert');
    expect(texts).toContain('Widget A is below safety threshold');
    expect(texts).toContain('System Info');
    expect(texts).toContain('Sync completed at 10:00 AM');
  });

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

  it('triggers slide-out animation and calls onClose when backdrop is tapped', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <AlertsPanel visible={true} onClose={mockOnClose} />,
      );
    });

    const backdropPressable = renderer!.root.findByProps({
      testID: 'alerts-backdrop-pressable',
    });

    await ReactTestRenderer.act(async () => {
      backdropPressable.props.onPress();
      jest.runAllTimers();
    });

    expect(mockOnClose).toHaveBeenCalledTimes(1);
  });

  it('triggers slide-out animation and calls onClose when close "✕" button is pressed', async () => {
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
      jest.runAllTimers();
    });

    expect(mockOnClose).toHaveBeenCalledTimes(1);
  });

  it('prevents multiple calls to onClose when tapped repeatedly during close animation', async () => {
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
      closeButton.props.onPress();
      jest.runAllTimers();
    });

    expect(mockOnClose).toHaveBeenCalledTimes(1);
  });
});
