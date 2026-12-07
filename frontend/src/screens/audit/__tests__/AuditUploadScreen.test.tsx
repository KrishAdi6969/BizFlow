import React from 'react';
import ReactTestRenderer from 'react-test-renderer';
import { Text } from 'react-native';
import { keepLocalCopy, pick } from '@react-native-documents/picker';
import { auditReportService } from '../../../services/auditReportService';
import { AuditUploadScreen } from '../AuditUploadScreen';
import { AuditButton } from '../auditStyles';

const mockGoBack = jest.fn();
const mockIsFocused = jest.fn();
jest.mock('@react-navigation/native', () => ({
  useNavigation: () => ({ goBack: mockGoBack }),
}));
jest.mock('../../../navigation/routes', () => ({
  useAppNavigation: () => ({ goBack: mockGoBack, isFocused: mockIsFocused }),
}));
jest.mock('@react-native-documents/picker', () => ({
  errorCodes: { OPERATION_CANCELED: 'CANCELED' },
  isErrorWithCode: (error: unknown) => error instanceof Error && 'code' in error,
  keepLocalCopy: jest.fn(),
  pick: jest.fn(),
  types: { pdf: 'application/pdf' },
}));
jest.mock('../../../services/auditReportService', () => ({
  auditReportService: { upload: jest.fn() },
}));

const picker = jest.mocked(pick);
const copy = jest.mocked(keepLocalCopy);
const upload = jest.mocked(auditReportService.upload);
const selection = {
  uri: 'content://reports/q3', name: 'q3.pdf', type: 'application/pdf',
  size: 100, nativeType: null, error: null, isVirtual: false,
  convertibleToMimeTypes: null, hasRequestedType: true,
};
let renderer: ReactTestRenderer.ReactTestRenderer;

const texts = () => renderer.root.findAllByType(Text).map(node => node.props.children);

async function selectFile() {
  const choose = renderer.root.findAll(node =>
    node.props.accessibilityRole === 'button'
    && node.props.accessibilityLabel === undefined
    && typeof node.props.onPress === 'function',
  )[0];
  await ReactTestRenderer.act(async () => {
    await choose.props.onPress();
  });
}

async function submit() {
  await ReactTestRenderer.act(async () => {
    await renderer.root.findByType(AuditButton).props.onPress();
  });
}

beforeEach(async () => {
  jest.resetAllMocks();
  mockIsFocused.mockReturnValue(true);
  await ReactTestRenderer.act(async () => {
    renderer = ReactTestRenderer.create(<AuditUploadScreen />);
  });
});

afterEach(async () => {
  await ReactTestRenderer.act(async () => renderer.unmount());
});

test('copies an Android content URI before uploading and returns to the report list', async () => {
  picker.mockResolvedValue([selection]);
  copy.mockResolvedValue([{ status: 'success', sourceUri: selection.uri, localUri: 'file:///cache/q3.pdf' }]);
  await selectFile();
  expect(copy).toHaveBeenCalledWith({
    destination: 'cachesDirectory', files: [{ uri: selection.uri, fileName: 'q3.pdf' }],
  });
  expect(texts()).toContain('q3.pdf');
  await submit();
  expect(upload).toHaveBeenCalledWith({ uri: 'file:///cache/q3.pdf', name: 'q3.pdf' });
  expect(mockGoBack).toHaveBeenCalledTimes(1);
});

test('rejects a non-PDF filename and keeps upload disabled', async () => {
  picker.mockResolvedValue([{ ...selection, name: 'report.txt' }]);
  await selectFile();
  expect(texts()).toContain('Choose a file with a .pdf extension.');
  expect(renderer.root.findByType(AuditButton).props.disabled).toBe(true);
  expect(upload).not.toHaveBeenCalled();
});

test('treats a canceled picker as a normal dismissal', async () => {
  picker.mockRejectedValue(Object.assign(new Error('Canceled'), { code: 'CANCELED' }));
  await selectFile();
  expect(renderer.root.findAllByType(Text).find(node => node.props.accessibilityRole === 'alert')).toBeUndefined();
  expect(renderer.root.findByType(AuditButton).props.disabled).toBe(true);
});

test('keeps a failed upload available for retry and allows clearing the selection', async () => {
  picker.mockResolvedValue([{ ...selection, uri: 'file:///q3.pdf' }]);
  upload.mockRejectedValue(new Error('Upload unavailable.'));
  await selectFile();
  await submit();
  expect(copy).not.toHaveBeenCalled();
  expect(texts()).toEqual(expect.arrayContaining(['Upload unavailable.', 'q3.pdf']));
  expect(renderer.root.findByType(AuditButton).props.disabled).toBe(false);
  expect(mockGoBack).not.toHaveBeenCalled();
  const remove = renderer.root.findByProps({ accessibilityLabel: 'Remove selected PDF' });
  await ReactTestRenderer.act(async () => remove.props.onPress());
  expect(texts()).not.toContain('q3.pdf');
  expect(renderer.root.findByType(AuditButton).props.disabled).toBe(true);
});
