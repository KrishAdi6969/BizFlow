import React from 'react';
import ReactTestRenderer from 'react-test-renderer';
import { Text, TextInput } from 'react-native';
import { AuditManualEntryScreen } from '../AuditManualEntryScreen';
import { AuditReportsProvider, useAuditReports } from '../AuditReports';
import { AuditButton } from '../auditStyles';
import { auditReportService } from '../../../services/auditReportService';
import { ApiError } from '../../../services/apiClient';

const mockGoBack = jest.fn();

jest.mock('@react-navigation/native', () => ({
  useNavigation: () => ({ navigate: jest.fn(), goBack: mockGoBack }),
}));

jest.mock('../../../navigation/routes', () => ({
  useAppNavigation: () => ({ navigate: jest.fn(), goBack: mockGoBack }),
}));

jest.mock('../../../services/auditReportService', () => ({
  auditReportService: { list: jest.fn(), createManual: jest.fn() },
}));

const createManual = jest.mocked(auditReportService.createManual);
let renderer: ReactTestRenderer.ReactTestRenderer;
let savedReports: ReturnType<typeof useAuditReports>['reports'] = [];

function ReportsSpy() {
  savedReports = useAuditReports().reports;
  return null;
}

async function render() {
  await ReactTestRenderer.act(async () => {
    renderer = ReactTestRenderer.create(
      <AuditReportsProvider>
        <AuditManualEntryScreen />
        <ReportsSpy />
      </AuditReportsProvider>,
    );
  });
}

async function fill(label: string, value: string) {
  await ReactTestRenderer.act(async () => {
    renderer.root
      .findAllByType(TextInput)
      .find(input => input.props.accessibilityLabel === label)!
      .props.onChangeText(value);
  });
}

async function save() {
  await ReactTestRenderer.act(async () => {
    await renderer.root.findByType(AuditButton).props.onPress();
  });
}

function texts() {
  return renderer.root.findAllByType(Text).map(t => t.props.children);
}

async function fillRequired() {
  await fill('Report title', 'Q3 audit');
  await fill('Audit date', '01/09/2026');
  await fill('Auditor', 'KPMG');
}

const saved = {
  id: '5',
  source: 'manual' as const,
  title: 'Q3 audit',
  date: '01/09/2026',
  auditor: 'KPMG',
  findings: '',
  amount: '1500.50',
};

beforeEach(async () => {
  jest.clearAllMocks();
  savedReports = [];
  await render();
});

afterEach(async () => {
  await ReactTestRenderer.act(async () => renderer.unmount());
});

test('shows an error for each missing required field and does not save', async () => {
  await save();

  expect(texts()).toEqual(
    expect.arrayContaining([
      'Report title is required.',
      'Audit date is required.',
      'Auditor is required.',
    ]),
  );
  expect(createManual).not.toHaveBeenCalled();
  expect(mockGoBack).not.toHaveBeenCalled();
});

test.each([
  ['Audit date', '31/02/2026', 'Enter a valid date as DD/MM/YYYY.'],
  ['Audit date', '01/01/2999', 'Audit date cannot be in the future.'],
  ['Amount (provisional)', '-5', 'Enter a positive amount with at most two decimal places.'],
  ['Amount (provisional)', '1.234', 'Enter a positive amount with at most two decimal places.'],
])('rejects %s "%s"', async (label, value, message) => {
  await fillRequired();
  await fill(label, value);
  await save();

  expect(texts()).toContain(message);
  expect(createManual).not.toHaveBeenCalled();
});

test('saves valid details to the backend and adds the saved report', async () => {
  createManual.mockResolvedValue(saved);
  await fillRequired();
  await fill('Amount (provisional)', '1500.50');
  await save();

  expect(createManual).toHaveBeenCalledWith({
    title: 'Q3 audit',
    date: '01/09/2026',
    auditor: 'KPMG',
    findings: '',
    amount: '1500.50',
  });
  expect(savedReports).toEqual([saved]);
  expect(mockGoBack).toHaveBeenCalled();
});

test('shows backend field errors and stays on the form', async () => {
  createManual.mockRejectedValue(
    new ApiError('auditor: Auditor is required.', 400, {
      auditor: 'Auditor is required.',
    }),
  );
  await fillRequired();
  await save();

  expect(texts()).toContain('Auditor is required.');
  expect(savedReports).toEqual([]);
  expect(mockGoBack).not.toHaveBeenCalled();
});

test('shows a network error and keeps the entered values', async () => {
  createManual.mockRejectedValue(new Error('Cannot reach the server.'));
  await fillRequired();
  await save();

  expect(mockGoBack).not.toHaveBeenCalled();
  const title = renderer.root
    .findAllByType(TextInput)
    .find(input => input.props.accessibilityLabel === 'Report title')!;
  expect(title.props.value).toBe('Q3 audit');
});
