import React from 'react';
import { ActivityIndicator, Modal, ScrollView, StyleSheet, Text, View } from 'react-native';
import ReactTestRenderer from 'react-test-renderer';
import * as ResponsiveModule from '../../../hooks/useResponsive';
import { AddEditItem } from '../AddEditItem';
import { InventoryList } from '../InventoryList';

const mockNavigate = jest.fn();
const mockGoBack = jest.fn();
const mockSignOut = jest.fn();
const mockFetchItems = jest.fn();
const mockFetchCategories = jest.fn();
let mockFocus: (() => void) | null = null;

jest.mock('@react-navigation/native', () => {
  const { useEffect } = require('react');
  return {
    useNavigation: () => ({ navigate: mockNavigate, goBack: mockGoBack }),
    useRoute: () => ({ params: {} }),
    // Run the focus callback on mount and keep a handle so tests can re-focus.
    useFocusEffect: (cb: () => void) => {
      mockFocus = cb;
      useEffect(() => {
        cb();
      }, [cb]);
    },
  };
});

jest.mock('../../../context/AuthContext', () => ({
  useAuth: () => ({
    token: 'test-token',
    businessId: '7',
    signOut: mockSignOut,
  }),
}));

jest.mock('../../../services/inventoryService', () => {
  class SessionExpiredError extends Error {}
  return {
    fetchItems: (...args: unknown[]) => mockFetchItems(...args),
    fetchCategories: (...args: unknown[]) => mockFetchCategories(...args),
    SessionExpiredError,
  };
});

const ITEMS = [
  { itemId: 1, name: 'Flour', sku: 'FL-1', unit: 'kg', quantity: 3, low: true },
  { itemId: 2, name: 'Milk', sku: 'MK-1', unit: 'l', quantity: 12, low: false },
];

const THREE_ITEMS = [
  { itemId: 1, name: 'Flour', sku: '1', unit: 'kg', quantity: 10, low: false },
  { itemId: 2, name: 'Sugar', sku: '500', unit: 'g', quantity: 2, low: true },
  { itemId: 3, name: 'Olive Oil', sku: '1', unit: 'L', quantity: 6, low: false },
];

const texts = (r: ReactTestRenderer.ReactTestRenderer) =>
  r.root.findAllByType(Text).map(t => [].concat(t.props.children).join(''));

const pressByTitle = (r: ReactTestRenderer.ReactTestRenderer, title: string) =>
  r.root.findAll(n => n.props.title === title && typeof n.props.onPress === 'function')[0].props.onPress();

async function flush() {
  await ReactTestRenderer.act(async () => {
    jest.advanceTimersByTime(300);
  });
  await ReactTestRenderer.act(async () => {});
}

async function renderList() {
  let renderer: ReactTestRenderer.ReactTestRenderer;
  await ReactTestRenderer.act(async () => {
    renderer = ReactTestRenderer.create(<InventoryList />);
  });
  await flush();
  return renderer!;
}

describe('InventoryList', () => {
  beforeEach(() => {
    jest.useFakeTimers();
    jest.clearAllMocks();
    mockFocus = null;
    mockFetchItems.mockResolvedValue(ITEMS);
    mockFetchCategories.mockResolvedValue([
      { id: 5, name: 'Baking' },
      { id: 6, name: 'Dairy' },
    ]);
  });

  afterEach(() => {
    jest.clearAllTimers();
    jest.useRealTimers();
    jest.restoreAllMocks();
  });

  // Checks the initial debounced load uses empty filters and renders every row.
  it('loads items on mount with default filters', async () => {
    const r = await renderList();
    expect(mockFetchItems).toHaveBeenLastCalledWith(
      { token: 'test-token', businessId: 7 },
      { q: '', lowOnly: false, categoryId: null },
    );
    const t = texts(r);
    expect(t.some(s => s.includes('Flour'))).toBe(true);
    expect(t.some(s => s.includes('Milk'))).toBe(true);
    expect(r.root.findAllByType(ActivityIndicator)).toHaveLength(0);
  });

  // Checks the search box is trimmed and debounced so only the final value is fetched.
  it('debounces search input and trims the query', async () => {
    const r = await renderList();
    mockFetchItems.mockClear();
    const search = r.root.find(n => n.props.placeholder === 'Search by name or SKU...' && n.props.onChangeText);
    await ReactTestRenderer.act(async () => {
      search.props.onChangeText(' fl');
    });
    await ReactTestRenderer.act(async () => {
      search.props.onChangeText(' flo ');
    });
    await flush();
    expect(mockFetchItems).toHaveBeenCalledTimes(1);
    expect(mockFetchItems).toHaveBeenLastCalledWith(
      expect.anything(),
      { q: 'flo', lowOnly: false, categoryId: null },
    );
  });

  // Checks the Low stock chip toggles and the All chip resets both filters.
  it('toggles low-stock filter and resets with All', async () => {
    const r = await renderList();
    await ReactTestRenderer.act(async () => pressByTitle(r, 'Low stock'));
    await flush();
    expect(mockFetchItems).toHaveBeenLastCalledWith(expect.anything(), {
      q: '',
      lowOnly: true,
      categoryId: null,
    });
    await ReactTestRenderer.act(async () => pressByTitle(r, 'All'));
    await flush();
    expect(mockFetchItems).toHaveBeenLastCalledWith(expect.anything(), {
      q: '',
      lowOnly: false,
      categoryId: null,
    });
  });

  // Checks the category picker fetches fresh categories and applies the chosen one.
  it('opens category picker, loads categories, and filters by selection', async () => {
    const r = await renderList();
    expect(r.root.findByType(Modal).props.visible).toBe(false);

    await ReactTestRenderer.act(async () => pressByTitle(r, 'Category'));
    expect(r.root.findByType(Modal).props.visible).toBe(true);
    expect(mockFetchCategories).toHaveBeenCalledWith({ token: 'test-token', businessId: 7 });
    expect(texts(r)).toEqual(expect.arrayContaining(['All categories', 'Baking', 'Dairy']));

    await ReactTestRenderer.act(async () => pressByTitle(r, 'Dairy'));
    expect(r.root.findByType(Modal).props.visible).toBe(false);
    await flush();
    expect(mockFetchItems).toHaveBeenLastCalledWith(expect.anything(), {
      q: '',
      lowOnly: false,
      categoryId: 6,
    });
    expect(texts(r)).toContain('Dairy');

    // "All categories" clears the selection again.
    await ReactTestRenderer.act(async () => pressByTitle(r, 'Dairy'));
    await ReactTestRenderer.act(async () => pressByTitle(r, 'All categories'));
    await flush();
    expect(mockFetchItems).toHaveBeenLastCalledWith(expect.anything(), {
      q: '',
      lowOnly: false,
      categoryId: null,
    });
  });

  // Checks Cancel closes the picker without changing the filter.
  it('closes picker on Cancel without changing the category', async () => {
    const r = await renderList();
    await ReactTestRenderer.act(async () => pressByTitle(r, 'Category'));
    mockFetchItems.mockClear();
    await ReactTestRenderer.act(async () => pressByTitle(r, 'Cancel'));
    await flush();
    expect(r.root.findByType(Modal).props.visible).toBe(false);
    expect(mockFetchItems).not.toHaveBeenCalled();
  });

  // Checks empty-state and category error messages.
  it('shows empty states and category load errors', async () => {
    mockFetchItems.mockResolvedValue([]);
    mockFetchCategories.mockRejectedValue(new Error('Category load failed'));
    const r = await renderList();
    expect(texts(r)).toContain('No items found.');

    await ReactTestRenderer.act(async () => pressByTitle(r, 'Category'));
    const t = texts(r);
    expect(t).toContain('Category load failed');
    expect(t).not.toContain('No categories yet.');
  });

  // Checks item load errors are shown and an expired session signs the user out.
  it('shows load error and signs out when the session expired', async () => {
    const { SessionExpiredError } = jest.requireMock('../../../services/inventoryService');
    mockFetchItems.mockRejectedValue(new SessionExpiredError('Session expired'));
    const r = await renderList();
    expect(texts(r)).toContain('Session expired');
    expect(texts(r)).not.toContain('No items found.');
    expect(mockSignOut).toHaveBeenCalled();
  });

  // Checks an older slower response cannot overwrite a newer one.
  it('ignores stale responses when a newer request exists', async () => {
    let resolveFirst: (v: unknown) => void = () => {};
    mockFetchItems.mockImplementationOnce(() => new Promise(res => (resolveFirst = res)));
    const r = await renderList();

    mockFetchItems.mockResolvedValueOnce([ITEMS[1]]);
    await ReactTestRenderer.act(async () => pressByTitle(r, 'Low stock'));
    await flush();
    await ReactTestRenderer.act(async () => {
      resolveFirst(ITEMS);
    });
    const t = texts(r);
    expect(t.some(s => s.includes('Milk'))).toBe(true);
    expect(t.some(s => s.includes('Flour'))).toBe(false);
  });

  // Checks returning to the screen refetches, and navigation buttons route correctly.
  it('refetches on focus and navigates from rows and buttons', async () => {
    const r = await renderList();
    mockFetchItems.mockClear();
    await ReactTestRenderer.act(async () => {
      mockFocus?.();
    });
    await flush();
    expect(mockFetchItems).toHaveBeenCalledTimes(1);

    await ReactTestRenderer.act(async () => pressByTitle(r, '+ Add item'));
    await ReactTestRenderer.act(async () => pressByTitle(r, 'History'));
    await ReactTestRenderer.act(async () => pressByTitle(r, 'Categories'));
    const row = r.root.findAll(n => n.props.low === true && typeof n.props.onPress === 'function')[0];
    await ReactTestRenderer.act(async () => row.props.onPress());
    expect(mockNavigate.mock.calls).toEqual([
      ['AddEditItem'],
      ['InventoryHistory'],
      ['Categories'],
      ['ItemDetail', { itemId: 1 }],
    ]);
  });

  it('stacks the search toolbar and omits maxWidth cap on phone viewports', async () => {
    mockFetchItems.mockResolvedValue(THREE_ITEMS);
    jest
      .spyOn(ResponsiveModule, 'useResponsive')
      .mockReturnValue(ResponsiveModule.getResponsiveInfo(390, 844));

    const r = await renderList();
    // Items always render as a single-column vertical list for clean scanning.
    const items = r.root.findAll(
      node => node.type === View && node.props.testID === 'inventory-list-item',
    );
    expect(items).toHaveLength(3);

    const toolbar = r.root.find(
      node => node.type === View && node.props.testID === 'inventory-toolbar',
    );
    expect(StyleSheet.flatten(toolbar.props.style).flexDirection).not.toBe('row');

    const container = r.root.find(
      node => node.type === View && node.props.testID === 'screen-content-container',
    );
    expect(StyleSheet.flatten(container.props.style).maxWidth).toBeUndefined();

    await ReactTestRenderer.act(async () => {
      r.unmount();
    });
  });

  it('aligns search and filters in a toolbar row and caps dialog width on tablets', async () => {
    mockFetchItems.mockResolvedValue(THREE_ITEMS);
    jest
      .spyOn(ResponsiveModule, 'useResponsive')
      .mockReturnValue(ResponsiveModule.getResponsiveInfo(768, 1024));

    const r = await renderList();
    // Items remain single-column inside their own scrollable container while toolbar/actions stay pinned.
    const listScroll = r.root.find(
      node => node.type === ScrollView && node.props.testID === 'inventory-list-scroll',
    );
    expect(listScroll).toBeDefined();

    const items = r.root.findAll(
      node => node.type === View && node.props.testID === 'inventory-list-item',
    );
    expect(items).toHaveLength(3);

    const toolbar = r.root.find(
      node => node.type === View && node.props.testID === 'inventory-toolbar',
    );
    expect(StyleSheet.flatten(toolbar.props.style).flexDirection).toBe('row');

    const container = r.root.find(
      node => node.type === View && node.props.testID === 'screen-content-container',
    );
    expect(StyleSheet.flatten(container.props.style).maxWidth).toBe(
      ResponsiveModule.LAYOUT_LIMITS.contentMaxWidth,
    );

    await ReactTestRenderer.act(async () => pressByTitle(r, 'Category'));
    const dialog = r.root.find(
      node => node.type === View && node.props.testID === 'inventory-category-dialog',
    );
    expect(StyleSheet.flatten(dialog.props.style).maxWidth).toBe(
      ResponsiveModule.LAYOUT_LIMITS.modalMaxWidth,
    );

    await ReactTestRenderer.act(async () => {
      r.unmount();
    });
  });

  it('constrains AddEditItem form to formMaxWidth on tablet viewports', async () => {
    jest
      .spyOn(ResponsiveModule, 'useResponsive')
      .mockReturnValue(ResponsiveModule.getResponsiveInfo(768, 1024));

    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(<AddEditItem />);
      await Promise.resolve();
      await Promise.resolve();
    });

    const container = renderer!.root.find(
      node => node.type === View && node.props.testID === 'screen-content-container',
    );
    expect(StyleSheet.flatten(container.props.style).maxWidth).toBe(
      ResponsiveModule.LAYOUT_LIMITS.formMaxWidth,
    );

    await ReactTestRenderer.act(async () => {
      renderer!.unmount();
    });
  });
});
