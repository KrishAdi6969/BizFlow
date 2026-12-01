import { ApiError, requestJson } from './apiClient';

/**
 * A saved report. Both kinds carry the fields of the manual entry form: typed in for manual
 * reports, extracted from the file for PDFs. A field a PDF does not contain is ''.
 */
export type SavedAuditReport = {
  id: string;
  title: string;
  /** Audit date as DD/MM/YYYY */
  date: string;
  auditor: string;
  findings: string;
  /** Two decimal places */
  amount: string;
} & (
  | { source: 'pdf'; filename: string; /** DD/MM/YYYY */ uploadedOn: string }
  | { source: 'manual' }
);

export type CreateManualAuditReport = {
  title: string;
  /** DD/MM/YYYY, as typed on the form */
  date: string;
  auditor: string;
  findings: string;
  /** Empty when not provided */
  amount: string;
};

const REPORTS_PATH = '/api/v1/audit/reports';

/** DD/MM/YYYY (form) -> YYYY-MM-DD (backend). */
export function toIsoDate(value: string): string {
  const [day, month, year] = value.split('/');
  return `${year}-${month}-${day}`;
}

/** YYYY-MM-DD (backend) -> DD/MM/YYYY (display). */
export function fromIsoDate(value: string): string {
  const [year, month, day] = value.split('-');
  return `${day}/${month}/${year}`;
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return !!value && typeof value === 'object';
}

function invalid(): never {
  throw new Error('Invalid audit report returned by the server.');
}

const ISO_DATE = /^\d{4}-\d{2}-\d{2}$/;

function optionalText(value: unknown): string {
  return typeof value === 'string' ? value : '';
}

function hasReportDetails(value: unknown): value is Record<string, unknown> & {
  id: string;
  title: string;
  createdAt: string;
} {
  return (
    isRecord(value) &&
    typeof value.id === 'string' &&
    typeof value.title === 'string' &&
    typeof value.createdAt === 'string' &&
    Number.isFinite(Date.parse(value.createdAt))
  );
}

function isOptionalAuditDate(value: unknown): boolean {
  return value == null || (typeof value === 'string' && ISO_DATE.test(value));
}

function parseReport(value: unknown): SavedAuditReport {
  if (!hasReportDetails(value) || !isOptionalAuditDate(value.auditDate)) {
    return invalid();
  }
  const amount = value.amount;
  const fields = {
    id: value.id,
    title: value.title,
    date: typeof value.auditDate === 'string' ? fromIsoDate(value.auditDate) : '',
    auditor: optionalText(value.auditor),
    findings: optionalText(value.findings),
    amount:
      amount === null || amount === undefined || amount === ''
        ? ''
        : Number(amount).toFixed(2),
  };

  if (value.source === 'pdf') {
    if (typeof value.filename !== 'string') {
      return invalid();
    }
    return {
      ...fields,
      source: 'pdf',
      filename: value.filename,
      uploadedOn: new Date(value.createdAt).toLocaleDateString('en-GB'),
    };
  }

  // Manual reports always have the required fields of the form
  if (value.source !== 'manual' || !fields.date || typeof value.auditor !== 'string') {
    return invalid();
  }
  return { ...fields, source: 'manual' };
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

  async createManual(entry: CreateManualAuditReport): Promise<SavedAuditReport> {
    const body = {
      title: entry.title.trim(),
      auditDate: toIsoDate(entry.date.trim()),
      auditor: entry.auditor.trim(),
      findings: entry.findings.trim() || null,
      amount: entry.amount.trim() ? Number(entry.amount.trim()) : null,
    };
    return parseReport(
      await requestJson(`${REPORTS_PATH}/manual`, {
        method: 'POST',
        body: JSON.stringify(body),
      }),
    );
  },

  async remove(id: string): Promise<void> {
    try {
      await requestJson(`${REPORTS_PATH}/${encodeURIComponent(id)}`, {
        method: 'DELETE',
      });
    } catch (error) {
      // Already gone (e.g. deleted on another device): the outcome the user wanted
      if (error instanceof ApiError && error.status === 404) {
        return;
      }
      throw error;
    }
  },
};
