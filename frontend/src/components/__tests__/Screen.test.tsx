import React from 'react';
import { StyleSheet, Text } from 'react-native';
import ReactTestRenderer from 'react-test-renderer';
import * as ResponsiveModule from '../../hooks/useResponsive';
import { colors } from '../../theme';
import { Screen } from '../Screen';

jest.mock('@react-navigation/native', () => ({
  useNavigation: () => ({ goBack: jest.fn() }),
}));

describe('Screen', () => {
  afterEach(() => {
    jest.restoreAllMocks();
  });

  // Checks that on phones, content stays full width with no tablet maxWidth constraint.
  it('renders full-width content on phone screens', async () => {
    jest
      .spyOn(ResponsiveModule, 'useResponsive')
      .mockReturnValue(ResponsiveModule.getResponsiveInfo(390, 844));

    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <Screen>
          <Text>Phone body</Text>
        </Screen>,
      );
    });

    const container = renderer!.root.findByProps({
      testID: 'screen-content-container',
    });
    const style = StyleSheet.flatten(container.props.style);
    expect(style.maxWidth).toBeUndefined();
  });

  // Checks that on tablets, default screens cap content width at contentMaxWidth (840).
  it('centers and constrains content width on tablet screens', async () => {
    jest
      .spyOn(ResponsiveModule, 'useResponsive')
      .mockReturnValue(ResponsiveModule.getResponsiveInfo(768, 1024));

    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <Screen>
          <Text>Tablet body</Text>
        </Screen>,
      );
    });

    const container = renderer!.root.findByProps({
      testID: 'screen-content-container',
    });
    const style = StyleSheet.flatten(container.props.style);
    expect(style.maxWidth).toBe(840);
    expect(style.alignSelf).toBe('center');
  });

  // Checks that variant="form" on tablets uses formMaxWidth (480) inside an elevated white card.
  it('wraps form screens in a centered elevated card on tablets', async () => {
    jest
      .spyOn(ResponsiveModule, 'useResponsive')
      .mockReturnValue(ResponsiveModule.getResponsiveInfo(768, 1024));

    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <Screen variant="form">
          <Text>Login form</Text>
        </Screen>,
      );
    });

    const container = renderer!.root.findByProps({
      testID: 'screen-content-container',
    });
    const style = StyleSheet.flatten(container.props.style);
    expect(style.maxWidth).toBe(480);
    expect(style.backgroundColor).toBe(colors.white);
  });
});
