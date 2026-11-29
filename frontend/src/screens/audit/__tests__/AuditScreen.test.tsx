import React from 'react';
import ReactTestRenderer from 'react-test-renderer';
import { Text } from 'react-native';
import { AuditScreen } from '../AuditScreen';
import { AuditReportsProvider } from '../AuditReports';
import { AuditButton } from '../auditStyles';
import { auditReportService } from '../../../services/auditReportService';


const mockNavigate = jest.fn();
const mockGoBack = jest.fn();

jest.mock('@react-navigation/native', () => ({
  useFocusEffect: (effect: React.EffectCallback) =>
    jest.requireActual('react').useEffect(effect, [effect]),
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

jest.mock('../../../context/AuthContext', () => ({
  useAuth: () => ({ token: 'token', businessId: '7' }),
}));

jest.mock('../../../services/auditReportService', () => ({
  auditReportService: { list: jest.fn(), createManual: jest.fn() },
}));

const list = jest.mocked(auditReportService.list);

async function render() {
  let renderer: ReactTestRenderer.ReactTestRenderer;
  await ReactTestRenderer.act(async () => {
    renderer = ReactTestRenderer.create(
      <AuditReportsProvider>
        <AuditScreen />
      </AuditReportsProvider>,
    );
  });
  return renderer!;
}

function texts(renderer: ReactTestRenderer.ReactTestRenderer) {
  return renderer.root.findAllByType(Text).map(t => t.props.children);
}

describe('AuditScreen', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    list.mockResolvedValue([]);
  });

  it('renders the empty saved report list', async () => {
    const renderer = await render();

    expect(texts(renderer)).toContain('Audit');
    expect(texts(renderer)).toContain('Saved reports');
    expect(texts(renderer)).toContain('No saved reports yet.');
  });

  it('shows reports saved in the backend and opens their details', async () => {
    list.mockResolvedValue([
      {
        id: '5',
        source: 'manual',
        title: 'Q3 audit',
        date: '01/09/2026',
        auditor: 'KPMG',
        findings: '',
        amount: '',
      },
    ]);
    const renderer = await render();

    expect(texts(renderer)).toContain('Q3 audit');
    expect(texts(renderer)).not.toContain('No saved reports yet.');

    const report = renderer.root.findAll(
      node =>
        node.props.accessibilityRole === 'button' &&
        typeof node.props.onPress === 'function' &&
        node.findAllByType(Text).some(t => t.props.children === 'Q3 audit'),
    )[0];
    await ReactTestRenderer.act(async () => {
      report.props.onPress();
    });
    expect(mockNavigate).toHaveBeenCalledWith('AuditReportDetails', {
      reportId: '5',
    });
  });

  it('shows uploaded PDFs by filename', async () => {
    list.mockResolvedValue([
      {
        id: 'saved-1',
        title: 'Quarterly Audit',
        source: 'pdf',
        filename: 'Quarterly Audit.pdf',
        uploadedOn: '15/01/2026',
        date: '',
        auditor: '',
        findings: '',
        amount: '',
      },
    ]);
    const renderer = await render();

    expect(texts(renderer)).toContain('Audit');
    expect(texts(renderer)).toContain('Saved reports');
    expect(texts(renderer)).toContain('Quarterly Audit.pdf');
  });

  it('shows the load error instead of an empty list', async () => {
    list.mockRejectedValue(new Error('Cannot reach the server.'));
    const renderer = await render();

    expect(texts(renderer)).toContain('Cannot reach the server.');
    expect(texts(renderer)).not.toContain('No saved reports yet.');
  });

  it('opens the upload screen when Upload PDF is pressed', async () => {
    const renderer = await render();
    const button = renderer.root
      .findAllByType(AuditButton)
      .find(item => item.props.title === 'Upload PDF')!;

    await ReactTestRenderer.act(async () => {
      button.props.onPress();
    });

    expect(mockNavigate).toHaveBeenCalledWith('AuditUpload');
  });
});
