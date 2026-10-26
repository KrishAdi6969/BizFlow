import React from 'react';
import ReactTestRenderer from 'react-test-renderer';
import { Text } from 'react-native';
import { AnalysisScreen } from '../AnalysisScreen';
import { Button } from '../../../components';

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

describe('AnalysisScreen', () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  it('renders analysis overview title and body', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(<AnalysisScreen />);
    });

    const root = renderer!.root;
    const texts = root.findAllByType(Text).map(t => t.props.children);

    expect(texts).toContain('Analysis');
    expect(texts).toContain('Analytics Overview');
  });

  it('navigates back to Home when button is pressed', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(<AnalysisScreen />);
    });

    const root = renderer!.root;
    const button = root.findByType(Button);

    await ReactTestRenderer.act(async () => {
      button.props.onPress();
    });

    expect(mockNavigate).toHaveBeenCalledWith('Home');
  });
});
