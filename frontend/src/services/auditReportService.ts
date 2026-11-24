import { requestJson } from './apiClient';

export type SavedAuditReport = {
  id: string;
  title: string;
  source: 'pdf';
  filename: string;
  date: string;
};

const REPORTS_PATH = '/api/v1/audit/reports';

function parseReport(value: unknown): SavedAuditReport {
  if (
    !value ||
    typeof value !== 'object' ||
    !('id' in value) ||
    typeof value.id !== 'string' ||
    !('title' in value) ||
    typeof value.title !== 'string' ||
    !('source' in value) ||
    value.source !== 'pdf' ||
    !('filename' in value) ||
    typeof value.filename !== 'string' ||
    !('createdAt' in value) ||
    typeof value.createdAt !== 'string' ||
    !Number.isFinite(Date.parse(value.createdAt))
  ) {
    throw new Error('Invalid audit report returned by the server.');
  }
  return {
    id: value.id,
    title: value.title,
    source: value.source,
    filename: value.filename,
    date: new Date(value.createdAt).toLocaleDateString('en-GB'),
  };
}

export const auditReportService = {
  async list(signal?: AbortSignal): Promise<SavedAuditReport[]> {
    const data = await requestJson(REPORTS_PATH, { signal });
    if (!Array.isArray(data)) {
      throw new Error('Invalid saved reports returned by the server.');
    }
    return data.map(parseReport);
  },

  async upload(file: { uri: string; name: string }): Promise<SavedAuditReport> {
    const body = new FormData();
    // React Native accepts URI-based file parts in addition to browser Blob values.
    body.append('file', {
      ...file,
      type: 'application/pdf',
    } as unknown as Blob);
    return parseReport(
      await requestJson(`${REPORTS_PATH}/pdf`, {
        method: 'POST',
        body,
        timeoutMs: 120000,
      }),
    );
  },
};
