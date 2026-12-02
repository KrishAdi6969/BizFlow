import React from 'react';
import { FlatList, Text } from 'react-native';
import Renderer, { act } from 'react-test-renderer';
import { ListOption } from '../ListOption';
import { SearchField } from '../SearchField';
import { SearchPage, SearchSelectField } from '../SearchSelectField';

const loadPage = jest.fn<Promise<SearchPage>, [string, number, AbortSignal]>();
const onChange = jest.fn();
let tree: Renderer.ReactTestRenderer;

function page(labels: string[], hasMore = false): SearchPage {
  return { options: labels.map(l => ({ label: l, value: l.toLowerCase() })), hasMore };
}

async function render() {
  await act(async () => {
    tree = Renderer.create(
      <SearchSelectField
        label="Item"
        valueLabel="All items"
        pinnedOptions={[{ label: 'All items', value: 'all' }]}
        loadPage={loadPage}
        onChange={onChange}
      />,
    );
  });
}

async function openPicker() {
  await act(async () => {
    tree.root.find(n => n.props.accessibilityLabel === 'Item' && n.props.onPress).props.onPress();
  });
  await act(async () => {
    jest.runOnlyPendingTimers();
  });
}

async function type(text: string) {
  await act(async () => tree.root.findByType(SearchField).props.onChangeText(text));
}

async function wait(ms: number) {
  await act(async () => {
    jest.advanceTimersByTime(ms);
  });
}

function shown(): string[] {
  return tree.root.findAllByType(ListOption).map(o => o.props.title);
}

// React Native loads FlatList and Modal (and on a cold Jest cache, compiles them) the first time
// they are used. Do that here, with its own generous timeout, so the first test is not charged for
// it and does not hit the 20s test timeout when many suites run in parallel.
beforeAll(async () => {
  await act(async () => {
    Renderer.create(<SearchSelectField label="Warm-up" valueLabel="" loadPage={loadPage} onChange={onChange} />)
      .unmount();
  });
  expect(FlatList).toBeDefined();
}, 120000);

beforeEach(() => {
  jest.useFakeTimers();
  loadPage.mockReset();
  onChange.mockReset();
});
afterEach(async () => {
  await act(async () => tree?.unmount());
  jest.useRealTimers();
});

test('loads the first page when opened, after the pinned options', async () => {
  loadPage.mockResolvedValue(page(['Flour', 'Olive oil']));
  await render();
  expect(loadPage).not.toHaveBeenCalled();

  await openPicker();

  expect(loadPage).toHaveBeenCalledWith('', 0, expect.anything());
  expect(shown()).toEqual(['All items', 'Flour', 'Olive oil']);
});

test('searches on the server once typing pauses, without the pinned options', async () => {
  loadPage.mockResolvedValue(page(['Flour']));
  await render();
  await openPicker();
  loadPage.mockClear();

  await type('f');
  await type('fl');
  await type('flo');
  await wait(299);
  expect(loadPage).not.toHaveBeenCalled();

  await wait(1);
  expect(loadPage).toHaveBeenCalledTimes(1);
  expect(loadPage).toHaveBeenCalledWith('flo', 0, expect.anything());
  expect(shown()).toEqual(['Flour']);
});

test('loads the next page at the end of the list while there are more', async () => {
  loadPage
    .mockResolvedValueOnce(page(['A1', 'A2'], true))
    .mockResolvedValueOnce(page(['A3'], false));
  await render();
  await openPicker();

  await act(async () => tree.root.findByType(FlatList).props.onEndReached());
  expect(loadPage).toHaveBeenLastCalledWith('', 1, expect.anything());
  expect(shown()).toEqual(['All items', 'A1', 'A2', 'A3']);

  await act(async () => tree.root.findByType(FlatList).props.onEndReached());
  expect(loadPage).toHaveBeenCalledTimes(2);
});

test('selecting an option reports it and closes the picker', async () => {
  loadPage.mockResolvedValue(page(['Flour']));
  await render();
  await openPicker();

  await act(async () => tree.root.findAllByType(ListOption)[1].props.onPress());

  expect(onChange).toHaveBeenCalledWith({ label: 'Flour', value: 'flour' });
  expect(tree.root.findAllByType(ListOption)).toHaveLength(0);
});

test('says when nothing matches', async () => {
  loadPage.mockResolvedValueOnce(page([])).mockResolvedValueOnce(page([]));
  await render();
  await openPicker();
  await type('zzz');
  await wait(300);

  const texts = tree.root.findAllByType(Text).map(t => t.props.children);
  expect(texts).toContain('No matches.');
});

test('shows a load error with a retry', async () => {
  loadPage.mockRejectedValueOnce(new Error('Offline')).mockResolvedValueOnce(page(['Flour']));
  await render();
  await openPicker();

  const texts = tree.root.findAllByType(Text).map(t => t.props.children);
  expect(texts).toContain('Offline');

  const retry = tree.root.find(n => n.props.title === 'Retry' && n.props.onPress);
  await act(async () => retry.props.onPress());
  expect(loadPage).toHaveBeenLastCalledWith('', 0, expect.anything());
  expect(shown()).toEqual(['All items', 'Flour']);
});
