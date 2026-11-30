import React, { useEffect } from 'react';
import ReactTestRenderer from 'react-test-renderer';
import { Text } from 'react-native';
import { AuditReportDetailsScreen } from '../AuditReportDetailsScreen';
import { AuditReportsProvider, useAuditReports } from '../AuditReports';
import { AuditButton } from '../auditStyles';
import { auditReportService, type SavedAuditReport as AuditReport } from '../../../services/auditReportService';

const mockGoBack = jest.fn();

jest.mock('@react-navigation/native', () => ({
  useNavigation: () => ({ navigate: jest.fn(), goBack: mockGoBack }),
}));

jest.mock('../../../services/auditReportService', () => ({
  auditReportService: { list: jest.fn(), createManual: jest.fn(), remove: jest.fn() },
}));

const remove = jest.mocked(auditReportService.remove);
const report: AuditReport = {
  id: '5',
  source: 'manual',
  title: 'Q3 audit',
  date: '01/09/2026',
  auditor: 'KPMG',
  findings: '',
  amount: '',
};
let renderer: ReactTestRenderer.ReactTestRenderer;
let savedReports: AuditReport[] = [];
let seeded: AuditReport = report;

function Seed() {
  const { setSavedReports, reports } = useAuditReports();
  useEffect(() => setSavedReports([seeded]), [setSavedReports]);
  savedReports = reports;
  return null;
}

async function render() {
  const props = {
    navigation: { goBack: mockGoBack },
    route: { params: { reportId: '5' } },
  } as unknown as React.ComponentProps<typeof AuditReportDetailsScreen>;
  await ReactTestRenderer.act(async () => {
    renderer = ReactTestRenderer.create(
      <AuditReportsProvider>
        <Seed />
        <AuditReportDetailsScreen {...props} />
      </AuditReportsProvider>,
    );
  });
}

async function press(title: string, index = 0) {
  await ReactTestRenderer.act(async () => {
    await renderer.root
      .findAllByType(AuditButton)
      .filter(button => button.props.title === title)
      [index].props.onPress();
  });
}

function texts() {
  return renderer.root.findAllByType(Text).map(t => t.props.children);
}

beforeEach(async () => {
  jest.clearAllMocks();
  seeded = report;
  await render();
});

afterEach(async () => {
  await ReactTestRenderer.act(async () => renderer.unmount());
});

test('asks for confirmation before deleting', async () => {
  await press('Delete report');

  expect(texts()).toContain('Delete report?');
  expect(remove).not.toHaveBeenCalled();
});

test('cancel keeps the report', async () => {
  await press('Delete report');
  await press('Cancel');

  expect(remove).not.toHaveBeenCalled();
  expect(savedReports).toEqual([report]);
  expect(mockGoBack).not.toHaveBeenCalled();
});

test('confirming deletes the report in the backend and returns to the list', async () => {
  remove.mockResolvedValue();
  await press('Delete report');
  await press('Delete report', 1);

  expect(remove).toHaveBeenCalledWith('5');
  expect(savedReports).toEqual([]);
  expect(mockGoBack).toHaveBeenCalled();
});

test('keeps the report and shows the error when deleting fails', async () => {
  remove.mockRejectedValue(new Error('Cannot reach the server.'));
  await press('Delete report');
  await press('Delete report', 1);

  expect(texts()).toContain('Cannot reach the server.');
  expect(savedReports).toEqual([report]);
  expect(mockGoBack).not.toHaveBeenCalled();
});

describe('PDF report', () => {
  const pdf: AuditReport = {
    id: '5',
    source: 'pdf',
    title: 'Q3 Stock Audit',
    filename: 'scan_0042.pdf',
    uploadedOn: '20/10/2026',
    date: '30/09/2026',
    auditor: 'Jane Doe',
    findings: '',
    amount: '1250.00',
  };

  async function renderPdf(value: AuditReport) {
    await ReactTestRenderer.act(async () => renderer.unmount());
    seeded = value;
    await render();
  }

  test('shows the extracted values under the manual entry field labels', async () => {
    await renderPdf(pdf);

    const shown = texts();
    for (const [label, value] of [
      ['Report title', 'Q3 Stock Audit'],
      ['Audit date', '30/09/2026'],
      ['Auditor', 'Jane Doe'],
      ['Findings (provisional)', 'Not found in PDF'],
      ['Amount (provisional)', '1250.00'],
    ]) {
      expect(shown[shown.indexOf(label) + 1]).toBe(value);
    }
    expect(shown).toContain('scan_0042.pdf');
    expect(shown).not.toContain(
      expect.stringContaining('No audit details could be read'),
    );
  });

  test('can be deleted like a manual report', async () => {
    await renderPdf(pdf);
    remove.mockResolvedValue();
    await press('Delete report');

    expect(texts()).toContain(
      'Q3 Stock Audit and its uploaded PDF will be removed from saved reports.',
    );

    await press('Delete report', 1);

    expect(remove).toHaveBeenCalledWith('5');
    expect(savedReports).toEqual([]);
    expect(mockGoBack).toHaveBeenCalled();
  });

  test('explains when nothing could be extracted', async () => {
    await renderPdf({ ...pdf, date: '', auditor: '', findings: '', amount: '' });

    expect(texts().join(' ')).toContain(
      'No audit details could be read from this PDF.',
    );
  });
});
