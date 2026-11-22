import React from 'react';
import ReactTestRenderer from 'react-test-renderer';
import { Text } from 'react-native';
import { AuditScreen } from '../AuditScreen';
import { AuditReportsProvider } from '../AuditReports';
import { AuditButton } from '../auditStyles';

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

  it('renders the saved report list', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <AuditReportsProvider>
          <AuditScreen />
        </AuditReportsProvider>,
      );
    });

    const root = renderer!.root;
    const texts = root.findAllByType(Text).map(t => t.props.children);

    expect(texts).toContain('Audit');
    expect(texts).toContain('Saved reports');
  });

  it('opens the upload screen when Upload PDF is pressed', async () => {
    let renderer: ReactTestRenderer.ReactTestRenderer;
    await ReactTestRenderer.act(async () => {
      renderer = ReactTestRenderer.create(
        <AuditReportsProvider>
          <AuditScreen />
        </AuditReportsProvider>,
      );
    });

    const root = renderer!.root;
    const button = root
      .findAllByType(AuditButton)
      .find(item => item.props.title === 'Upload PDF')!;

    await ReactTestRenderer.act(async () => {
      button.props.onPress();
    });

    expect(mockNavigate).toHaveBeenCalledWith('AuditUpload');
  });
});
