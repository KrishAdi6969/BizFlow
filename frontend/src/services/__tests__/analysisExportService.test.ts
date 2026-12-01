import { errorCodes, saveDocuments } from '@react-native-documents/picker';
import ReactNativeBlobUtil from 'react-native-blob-util';
import { saveAnalysisReport } from '../analysisExportService';
import { apiFetch } from '../apiClient';

jest.mock('../apiClient', () => ({ apiFetch: jest.fn() }));
jest.mock('react-native-blob-util', () => ({
  __esModule: true,
  default: {
    fs: {
      dirs: { CacheDir: '/cache' },
      mkdir: jest.fn(),
      writeFile: jest.fn(),
      unlink: jest.fn().mockResolvedValue(undefined),
    },
  },
}));
jest.mock('@react-native-documents/picker', () => ({
  saveDocuments: jest.fn(),
  errorCodes: { OPERATION_CANCELED: 'OPERATION_CANCELED' },
  isErrorWithCode: (error: unknown) =>
    !!error && typeof error === 'object' && 'code' in error,
}));

const download = jest.mocked(apiFetch);
const picker = jest.mocked(saveDocuments);
const fs = jest.mocked(ReactNativeBlobUtil.fs);
const originalFileReader = Object.getOwnPropertyDescriptor(
  globalThis,
  'FileReader',
);

function respond(mimeType: string, base64: string) {
  download.mockResolvedValueOnce({
    headers: { get: () => mimeType },
    blob: jest.fn().mockResolvedValue({}),
  } as unknown as Response);
  Object.defineProperty(globalThis, 'FileReader', {
    configurable: true,
    value: jest.fn(() => {
      const reader = {
        result: `data:${mimeType};base64,${base64}`,
        onload: () => {},
        readAsDataURL: () => reader.onload(),
      };
      return reader;
    }),
  });
}

afterEach(() => {
  if (originalFileReader) {
    Object.defineProperty(globalThis, 'FileReader', originalFileReader);
  } else {
    Reflect.deleteProperty(globalThis, 'FileReader');
  }
  jest.clearAllMocks();
});

test.each([
  ['PDF', 'application/pdf', 'JVBERg=='],
  ['CSV', 'text/csv', 'Y29sLHZhbHVl'],
] as const)(
  'downloads and saves %s with the original bytes',
  async (format, mime, bytes) => {
    respond(mime, bytes);
    picker.mockResolvedValueOnce([
      { uri: 'file:///saved', name: 'My report', error: null },
    ]);

    const name = await saveAnalysisReport({
      report: 'STOCK_CONSUMPTION',
      period: '2026-11',
      format,
    });
    const fileName = `bizflow-stock-consumption-2026-11.${format.toLowerCase()}`;
    expect(name).toBe('My report');
    expect(download).toHaveBeenCalledWith(
      `/api/v1/analysis/export?report=STOCK_CONSUMPTION&period=2026-11&format=${format}`,
      expect.objectContaining({ headers: { Accept: mime } }),
    );
    const [folder] = fs.mkdir.mock.calls[0];
    expect(fs.writeFile).toHaveBeenCalledWith(
      `${folder}/${fileName}`,
      bytes,
      'base64',
    );
    expect(picker).toHaveBeenCalledWith({
      fileName,
      mimeType: mime,
      sourceUris: [`file://${folder}/${fileName}`],
    });
    expect(fs.unlink).toHaveBeenCalledWith(folder);
  },
);

test('cleans up the cache when the user cancels Save As', async () => {
  respond('application/pdf', 'JVBERg==');
  picker.mockRejectedValueOnce({ code: errorCodes.OPERATION_CANCELED });

  await expect(
    saveAnalysisReport({ report: 'FULL', period: '2026-11', format: 'PDF' }),
  ).resolves.toBeUndefined();
  expect(fs.unlink).toHaveBeenCalledWith(fs.mkdir.mock.calls[0][0]);
});
