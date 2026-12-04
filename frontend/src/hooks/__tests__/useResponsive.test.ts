import React from 'react';
import ReactTestRenderer from 'react-test-renderer';
import {
  getResponsiveInfo,
  ResponsiveInfo,
  useResponsive,
} from '../useResponsive';

describe('useResponsive', () => {
  // Checks standard phone dimensions map to phone breakpoints and 2-col dashboard / 1-col lists.
  it('classifies standard phone portrait widths correctly', () => {
    const info = getResponsiveInfo(390, 844);

    expect(info.isPhone).toBe(true);
    expect(info.isTablet).toBe(false);
    expect(info.isLargeTablet).toBe(false);
    expect(info.isLandscape).toBe(false);
    expect(info.gridColumns).toBe(2);
    expect(info.listColumns).toBe(1);
  });

  // Checks tablet portrait dimensions activate tablet breakpoints and wider grids.
  it('classifies tablet portrait widths correctly', () => {
    const info = getResponsiveInfo(768, 1024);

    expect(info.isPhone).toBe(false);
    expect(info.isTablet).toBe(true);
    expect(info.isLargeTablet).toBe(false);
    expect(info.isLandscape).toBe(false);
    expect(info.gridColumns).toBe(3);
    expect(info.listColumns).toBe(2);
    expect(info.formMaxWidth).toBe(480);
    expect(info.contentMaxWidth).toBe(840);
  });

  // Checks wide tablet landscape dimensions activate isLargeTablet and isLandscape.
  it('classifies large tablet landscape widths correctly', () => {
    const info = getResponsiveInfo(1280, 800);

    expect(info.isTablet).toBe(true);
    expect(info.isLargeTablet).toBe(true);
    expect(info.isLandscape).toBe(true);
    expect(info.gridColumns).toBe(3);
    expect(info.listColumns).toBe(2);
  });

  // Verifies the React hook mounts and returns valid ResponsiveInfo from useWindowDimensions.
  it('returns responsive metrics when called inside a React component', () => {
    let captured: ResponsiveInfo | undefined;
    function Probe() {
      captured = useResponsive();
      return null;
    }

    ReactTestRenderer.act(() => {
      ReactTestRenderer.create(React.createElement(Probe));
    });

    expect(captured).toBeDefined();
    expect(captured!.width).toBeGreaterThan(0);
    expect(captured!.height).toBeGreaterThan(0);
  });
});
