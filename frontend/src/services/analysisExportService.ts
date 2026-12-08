import {
  errorCodes,
  isErrorWithCode,
  saveDocuments,
} from '@react-native-documents/picker';
import { apiFetch } from './apiClient';

export const exportReports = [
  { label: 'Full intelligence', value: 'FULL' },
  { label: 'Procurement spending', value: 'PROCUREMENT_SPENDING' },
  { label: 'Stock consumption', value: 'STOCK_CONSUMPTION' },
  { label: 'Supplier comparison', value: 'SUPPLIER_COMPARISON' },
  { label: 'Forecasting', value: 'FORECASTING' },
  { label: 'Anomalies', value: 'ANOMALIES' },
] as const;

export const exportFormats = [
  { label: 'PDF', value: 'PDF' },
  { label: 'CSV', value: 'CSV' },
] as const;

type ExportRequest = {
  report: (typeof exportReports)[number]['value'];
  period: string;
  format: (typeof exportFormats)[number]['value'];
};

function toBase64(blob: Blob): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onerror = () =>
      reject(new Error('Unable to read the downloaded report.'));
    reader.onload = () => {
      const result = reader.result;
      const marker = ';base64,';
      const start = typeof result === 'string' ? result.indexOf(marker) : -1;
      if (typeof result !== 'string' || start < 0) {
        reject(new Error('Unable to read the downloaded report.'));
        return;
      }
      resolve(result.slice(start + marker.length));
    };
    reader.readAsDataURL(blob);
  });
}

export async function saveAnalysisReport({
  report,
  period,
  format,
}: ExportRequest): Promise<string | undefined> {
  const mimeType = format === 'PDF' ? 'application/pdf' : 'text/csv';
  const fileName = `bizflow-${report
    .toLowerCase()
    .replace(/_/g, '-')}-${period}.${format.toLowerCase()}`;
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 45000);
  let data: string;
  try {
    const response = await apiFetch(
      `/api/v1/analysis/export?report=${report}&period=${encodeURIComponent(
        period,
      )}&format=${format}`,
      { headers: { Accept: mimeType }, signal: controller.signal },
    );
    if (
      response.headers.get('content-type')?.split(';')[0].trim() !== mimeType
    ) {
      throw new Error('The server returned an unexpected report format.');
    }
    data = await toBase64(await response.blob());
    if (!data) {
      throw new Error('The downloaded report was empty.');
    }
  } catch (error) {
    if (controller.signal.aborted) {
      throw new Error(
        'The report took too long to download. Please try again.',
      );
    }
    if (error instanceof TypeError) {
      throw new Error(
        'Cannot reach the server. Check your connection and try again.',
      );
    }
    throw error;
  } finally {
    clearTimeout(timeout);
  }

  const blobUtil: typeof import('react-native-blob-util') = require('react-native-blob-util');
  const { fs } = blobUtil.default;
  const folder = `${
    fs.dirs.CacheDir
  }/bizflow-export-${Date.now()}-${Math.random().toString(36).slice(2)}`;
  const path = `${folder}/${fileName}`;
  await fs.mkdir(folder);
  try {
    await fs.writeFile(path, data, 'base64');
    const [saved] = await saveDocuments({
      sourceUris: [encodeURI(`file://${path}`)],
      mimeType,
      fileName,
    });
    if (saved.error) {
      throw new Error(
        'Unable to save the report. Choose another location and try again.',
      );
    }
    return saved.name ?? fileName;
  } catch (error) {
    if (
      isErrorWithCode(error) &&
      error.code === errorCodes.OPERATION_CANCELED
    ) {
      return undefined;
    }
    throw error;
  } finally {
    await fs.unlink(folder).catch(() => {});
  }
}
