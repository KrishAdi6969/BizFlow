import React from 'react';
import { Text, View } from 'react-native';
import Renderer, { act } from 'react-test-renderer';
import { LineChart } from '../LineChart';

jest.mock('react-native-svg', () => {
  const mockReact = require('react');
  const host = (name: string) => (props: { children?: React.ReactNode }) =>
    mockReact.createElement(name, props, props.children);
  return {
    __esModule: true,
    default: host('Svg'),
    Polyline: host('Polyline'),
    Circle: host('Circle'),
    Line: host('Line'),
  };
});

const DATA = [
  { label: 'Nov 1', value: 0 },
  { label: 'Nov 2', value: 5 },
  { label: 'Nov 3', value: 10 },
];

let tree: Renderer.ReactTestRenderer;

async function render(element: React.ReactElement, width = 212) {
  await act(async () => {
    tree = Renderer.create(element);
  });
  // The chart measures its width before drawing
  const measured = tree.root.findAll(
    node => node.type === View && typeof node.props.onLayout === 'function',
  )[0];
  if (measured) {
    await act(async () => {
      measured.props.onLayout({ nativeEvent: { layout: { width, height: 0, x: 0, y: 0 } } });
    });
  }
}

function texts(): string[] {
  return tree.root.findAllByType(Text).map(t => [].concat(t.props.children).join(''));
}

afterEach(async () => {
  await act(async () => tree?.unmount());
});

test('shows the empty text when there is no data', async () => {
  await render(<LineChart data={[]} emptyText="No consumption in this period." />);

  expect(texts()).toContain('No consumption in this period.');
  expect(tree.root.findAll(n => (n.type as unknown) === 'Polyline')).toHaveLength(0);
});

test('plots points left to right, scaled to the highest value', async () => {
  await render(<LineChart data={DATA} height={100} />);

  const line = tree.root.find(n => (n.type as unknown) === 'Polyline');
  // 6px padding on each side: x = 6..206, y = 106 (zero) .. 6 (max)
  expect(line.props.points).toBe('6,106 106,56 206,6');
});

test('draws a flat line along the bottom when every value is zero', async () => {
  await render(<LineChart data={DATA.map(d => ({ ...d, value: 0 }))} height={100} />);

  const line = tree.root.find(n => (n.type as unknown) === 'Polyline');
  expect(line.props.points).toBe('6,106 106,106 206,106');
});

test('centres a single point', async () => {
  await render(<LineChart data={[{ label: 'Nov 1', value: 4 }]} height={100} />);

  const dots = tree.root.findAll(n => (n.type as unknown) === 'Circle');
  expect(dots).toHaveLength(1);
  expect(dots[0].props.cx).toBe(106);
  expect(dots[0].props.cy).toBe(6);
});

test('labels the axis with the highest value and skips crowded x labels', async () => {
  const data = ['a', 'b', 'c', 'd', 'e', 'f'].map((label, i) => ({ label, value: i }));
  await render(<LineChart data={data} maxLabels={3} formatValue={v => `${v} kg`} />);

  expect(texts()).toEqual(expect.arrayContaining(['5 kg', '0', 'a', 'c', 'e']));
  expect(texts()).not.toContain('b');
});

test('describes every point for screen readers', async () => {
  await render(<LineChart data={DATA} formatValue={v => `${v} kg`} />);

  const chart = tree.root.find(n => n.type === View && n.props.accessible === true);
  expect(chart.props.accessibilityLabel).toBe(
    'Line chart. Nov 1: 0 kg, Nov 2: 5 kg, Nov 3: 10 kg',
  );
});
