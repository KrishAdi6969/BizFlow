import React from 'react';
import { Animated } from 'react-native';
import ReactTestRenderer from 'react-test-renderer';
import { HomeHeader } from '../HomeHeader';

describe('HomeHeader', () => {
  beforeEach(() => {
    jest.useFakeTimers();
  });

  afterEach(() => {
    jest.runOnlyPendingTimers();
    jest.useRealTimers();
    jest.restoreAllMocks();
  });

  // Verifies AC 5: an animated pulsating dot appears on the bell icon when unread alerts exist.
  it('renders a pulsating unread dot when hasUnreadAlerts is true', async () => {
    const loopSpy = jest.spyOn(Animated, 'loop');

    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(<HomeHeader hasUnreadAlerts={true} />);
    });

    const dot = renderer!.root.findByProps({ testID: 'home-alerts-unread-dot' });
    expect(dot).toBeDefined();
    expect(loopSpy).toHaveBeenCalled();

    await ReactTestRenderer.act(async () => {
      renderer!.unmount();
    });
  });

  // Verifies AC 6: no unread dot is rendered and no loop animation runs when there are no unread alerts.
  it('hides the unread dot when hasUnreadAlerts is false', async () => {
    const loopSpy = jest.spyOn(Animated, 'loop');

    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(<HomeHeader hasUnreadAlerts={false} />);
    });

    const dots = renderer!.root.findAllByProps({ testID: 'home-alerts-unread-dot' });
    expect(dots).toHaveLength(0);
    expect(loopSpy).not.toHaveBeenCalled();
  });
});
