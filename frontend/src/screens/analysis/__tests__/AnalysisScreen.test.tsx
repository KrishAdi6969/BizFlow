import React from 'react';
import ReactTestRenderer from 'react-test-renderer';
import { Text } from 'react-native';
import { AnalysisScreen } from '../AnalysisScreen';
import { Button, ListOption } from '../../../components';

const mockNavigate = jest.fn();
const mockGoBack = jest.fn();

jest.mock('@react-navigation/native', () => ({
  useNavigation: () => ({
    navigate: mockNavigate,
    goBack: mockGoBack,
  }),
}));

jest.mock('../../../navigation/routes', () => ({
  useAppNavigation: () => ({
    navigate: mockNavigate,
    goBack: mockGoBack,
  }),
}));

async function render() {
  let renderer: ReactTestRenderer.ReactTestRenderer;
  await ReactTestRenderer.act(async () => {
    renderer = ReactTestRenderer.create(<AnalysisScreen />);
  });
  return renderer!.root;
}

describe('AnalysisScreen', () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  it('lists the analysis reports and the export button', async () => {
    const root = await render();
    const texts = root.findAllByType(Text).map(t => t.props.children);

    expect(texts).toContain('Analysis');
    expect(root.findAllByType(ListOption).map(o => o.props.title)).toEqual([
      'Procurement spending',
      'Stock consumption',
      'Forecasting',
      'Anomalies',
      'Supplier comparison',
      'Equipment reference',
    ]);
    expect(root.findByType(Button).props.title).toBe('Export report');
  });

  it('opens Procurement spending', async () => {
    const root = await render();
    const option = root
      .findAllByType(ListOption)
      .find(o => o.props.title === 'Procurement spending')!;

    await ReactTestRenderer.act(async () => {
      option.props.onPress();
    });

    expect(mockNavigate).toHaveBeenCalledWith('ProcurementSpending');
  });

  it('opens Forecasting', async () => {
    const root = await render();
    const option = root
      .findAllByType(ListOption)
      .find(o => o.props.title === 'Forecasting')!;

    await ReactTestRenderer.act(async () => {
      option.props.onPress();
    });

    expect(mockNavigate).toHaveBeenCalledWith('Forecast');
  });

  it('opens Anomalies', async () => {
    const root = await render();
    const option = root
      .findAllByType(ListOption)
      .find(o => o.props.title === 'Anomalies')!;

    await ReactTestRenderer.act(async () => {
      option.props.onPress();
    });

    expect(mockNavigate).toHaveBeenCalledWith('Anomalies');
  });

  it('opens Stock consumption', async () => {
    const root = await render();
    const option = root
      .findAllByType(ListOption)
      .find(o => o.props.title === 'Stock consumption')!;

    await ReactTestRenderer.act(async () => {
      option.props.onPress();
    });

    expect(mockNavigate).toHaveBeenCalledWith('StockConsumption');
  });

  it('opens Equipment reference', async () => {
    const root = await render();
    const option = root
      .findAllByType(ListOption)
      .find(o => o.props.title === 'Equipment reference')!;

    await ReactTestRenderer.act(async () => {
      option.props.onPress();
    });

    expect(mockNavigate).toHaveBeenCalledWith('EquipmentReference');
  });

  it('does not navigate for reports that are not built yet', async () => {
    const root = await render();
    const others = root
      .findAllByType(ListOption)
      .filter(
        o => ![
            'Procurement spending',
            'Stock consumption',
            'Forecasting',
            'Anomalies',
            'Equipment reference',
          ].includes(o.props.title),
      );

    await ReactTestRenderer.act(async () => {
      others.forEach(o => o.props.onPress());
    });

    expect(mockNavigate).not.toHaveBeenCalled();
  });
});
