import { useWindowDimensions } from 'react-native';

/**
 * Shared screen-width breakpoints matching Material Design 3 window size classes:
 * - Phone (compact): < 600dp
 * - Tablet (medium): 600dp – 899dp
 * - Large tablet (expanded): >= 900dp
 */
export const BREAKPOINTS = {
  tablet: 600,
  largeTablet: 900,
} as const;

export const LAYOUT_LIMITS = {
  formMaxWidth: 480,
  contentMaxWidth: 840,
  modalMaxWidth: 460,
} as const;

export type ResponsiveInfo = {
  width: number;
  height: number;
  isPhone: boolean;
  isTablet: boolean;
  isLargeTablet: boolean;
  isLandscape: boolean;
  /** Number of columns for dashboard module grids (2 on phone, 3 on tablet). */
  gridColumns: number;
  /** Number of columns for card lists (1 on phone, 2 on tablet). */
  listColumns: number;
  formMaxWidth: number;
  contentMaxWidth: number;
  modalMaxWidth: number;
};

/** Pure breakpoint calculation separated from the React hook for deterministic unit testing. */
export function getResponsiveInfo(width: number, height: number): ResponsiveInfo {
  const isTablet = width >= BREAKPOINTS.tablet;
  const isLargeTablet = width >= BREAKPOINTS.largeTablet;

  return {
    width,
    height,
    isPhone: !isTablet,
    isTablet,
    isLargeTablet,
    isLandscape: width > height,
    gridColumns: isTablet ? 3 : 2,
    listColumns: isTablet ? 2 : 1,
    formMaxWidth: LAYOUT_LIMITS.formMaxWidth,
    contentMaxWidth: LAYOUT_LIMITS.contentMaxWidth,
    modalMaxWidth: LAYOUT_LIMITS.modalMaxWidth,
  };
}

/**
 * Reactive layout hook powered by `useWindowDimensions` so layouts automatically
 * adapt to Android tablets and portrait/landscape rotation without static sizing.
 */
export function useResponsive(): ResponsiveInfo {
  const { width, height } = useWindowDimensions();
  return getResponsiveInfo(width, height);
}

/**
 * Splits a flat list into evenly sized rows for the active breakpoint's column
 * count, avoiding brittle percentage-width math across phone and tablet grids.
 */
export function chunkIntoRows<T>(items: T[], columns: number): T[][] {
  const safeColumns = Math.max(1, columns);
  const rows: T[][] = [];
  for (let i = 0; i < items.length; i += safeColumns) {
    rows.push(items.slice(i, i + safeColumns));
  }
  return rows;
}
