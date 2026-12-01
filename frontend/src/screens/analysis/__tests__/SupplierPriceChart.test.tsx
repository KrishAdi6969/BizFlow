import { Text, View } from 'react-native';
import Renderer, { act } from 'react-test-renderer';
import { SupplierPriceChart } from '../SupplierPriceChart';

test('groups available prices by month and identifies each supplier', async () => {
  let tree: Renderer.ReactTestRenderer;
  await act(async () => {
    tree = Renderer.create(
      <SupplierPriceChart
        periods={[
          { key: '2026-10-01', label: 'Oct 26' },
          { key: '2026-11-01', label: 'Nov 26' },
        ]}
        suppliers={[
          {
            name: 'B',
            color: '#0f766e',
            prices: new Map([['2026-11-01', 20]]),
          },
          {
            name: 'C',
            color: '#1d4ed8',
            prices: new Map([['2026-11-01', 30]]),
          },
        ]}
      />,
    );
  });

  const bars = tree!.root
    .findAllByType(View)
    .filter(view => view.props.accessible);
  expect(bars.map(bar => bar.props.accessibilityLabel)).toEqual([
    'Nov 26, B, 20.00',
    'Nov 26, C, 30.00',
  ]);
  expect(
    tree!.root.findAllByType(Text).map(text => text.props.children),
  ).toEqual(['20.00', '30.00', 'Nov 26', 'B', 'C']);
  await act(async () => tree!.unmount());
});
