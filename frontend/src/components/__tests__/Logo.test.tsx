import React from 'react';
import { Image } from 'react-native';
import ReactTestRenderer from 'react-test-renderer';
import { Logo } from '../Logo';

describe('Logo', () => {
  it('renders default auth variant with primary darker green theme', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(<Logo />);
    });

    const root = renderer!.root;
    const image = root.findByType(Image);
    expect(image).toBeDefined();
    expect(image.props.accessibilityLabel).toBe('BizFlow Logo');
    expect(image.props.accessibilityRole).toBe('image');
    expect(image.props.style).toEqual(
      expect.arrayContaining([
        expect.objectContaining({ tintColor: '#0f766e' }),
      ]),
    );
  });

  it('renders header variant with compact styling', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(<Logo variant="header" />);
    });

    const root = renderer!.root;
    const image = root.findByType(Image);
    expect(image).toBeDefined();
    expect(image.props.style).toEqual(
      expect.arrayContaining([
        expect.objectContaining({ width: 116, height: 32 }),
      ]),
    );
  });

  it('supports white logo theme variant', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(<Logo theme="white" />);
    });

    const root = renderer!.root;
    const image = root.findByType(Image);
    expect(image).toBeDefined();
    expect(image.props.source).toBeDefined();
  });
});
