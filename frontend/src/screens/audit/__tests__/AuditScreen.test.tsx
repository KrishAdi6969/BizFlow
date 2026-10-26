import React from 'react';
import ReactTestRenderer from 'react-test-renderer';
import { Text } from 'react-native';
import { AuditScreen } from '../AuditScreen';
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

describe('AuditScreen', () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  it('renders audit records title and body', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(<AuditScreen />);
    });

    const root = renderer!.root;
    const texts = root.findAllByType(Text).map(t => t.props.children);

    expect(texts).toContain('Audit');
    expect(texts).toContain('Audit Records');
  });

  it('navigates back to Home when button is pressed', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(<AuditScreen />);
    });

    const root = renderer!.root;
    const button = root.findByType(Button);

    await ReactTestRenderer.act(async () => {
      button.props.onPress();
    });

    expect(mockNavigate).toHaveBeenCalledWith('Home');
  });
});
