import React from 'react';
import { StyleSheet, Text } from 'react-native';
import ReactTestRenderer from 'react-test-renderer';
import * as ResponsiveModule from '../../../hooks/useResponsive';
import { colors } from '../../../theme';
import { LoginScreen } from '../LoginScreen';

jest.mock('../../../navigation/routes', () => ({
  useAppNavigation: () => ({
    navigate: jest.fn(),
    goBack: jest.fn(),
  }),
}));

jest.mock('../../../context/AuthContext', () => ({
  useAuth: () => ({
    signIn: jest.fn(),
  }),
}));

describe('LoginScreen', () => {
  afterEach(() => {
    jest.restoreAllMocks();
  });

  // Checks that LoginScreen renders inside the 480px centered elevated form card on tablets.
  it('uses the centered elevated form card layout on tablet displays', async () => {
    jest
      .spyOn(ResponsiveModule, 'useResponsive')
      .mockReturnValue(ResponsiveModule.getResponsiveInfo(768, 1024));

    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(<LoginScreen />);
    });

    const container = renderer!.root.findByProps({
      testID: 'screen-content-container',
    });
    const style = StyleSheet.flatten(container.props.style);
    expect(style.maxWidth).toBe(480);
    expect(style.backgroundColor).toBe(colors.white);

    const texts = renderer!.root.findAllByType(Text).map(t => t.props.children);
    expect(texts).toContain('Login');
    expect(texts).toContain('Forgot password?');
  });
});
