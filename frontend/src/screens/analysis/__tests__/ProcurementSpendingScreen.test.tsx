import ReactTestRenderer from 'react-test-renderer';
import { Text } from 'react-native';
import { ProcurementSpendingScreen } from '../ProcurementSpendingScreen';
import { FilterChip } from '../../../components';

jest.mock('@react-navigation/native', () => ({
  useNavigation: () => ({ navigate: jest.fn(), goBack: jest.fn() }),
}));

const today = new Date(2026, 10, 22);

async function render() {
  let renderer: ReactTestRenderer.ReactTestRenderer;
  await ReactTestRenderer.act(async () => {
    renderer = ReactTestRenderer.create(<ProcurementSpendingScreen today={today} />);
  });
  return renderer!.root;
}

const allText = (root: ReactTestRenderer.ReactTestInstance) =>
  root
    .findAllByType(Text)
    .map(t => [].concat(t.props.children).join(''))
    .join('\n');

describe('ProcurementSpendingScreen', () => {
  it('shows total, comparison and both breakdowns', async () => {
    const text = allText(await render());
    expect(text).toContain('Total procurement spending');
    expect(text).toContain('Previous period');
    expect(text).toContain('By supplier');
    expect(text).toContain('By inventory category');
    expect(text).toContain('Oct 24, 2026 – Nov 22, 2026');
  });

  it('switches range preset and grouping', async () => {
    const root = await render();
    const chip = (title: string) =>
      root.findAllByType(FilterChip).find(c => c.props.title === title)!;

    await ReactTestRenderer.act(async () => chip('Last 7 days').props.onPress());
    expect(allText(root)).toContain('Nov 16, 2026 – Nov 22, 2026');

    await ReactTestRenderer.act(async () => chip('Month').props.onPress());
    expect(chip('Month').props.selected).toBe(true);
    expect(allText(root)).toContain('per month');
  });
});
