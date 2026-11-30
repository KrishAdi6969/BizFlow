import AsyncStorage from '@react-native-async-storage/async-storage';
import { auditReportService } from '../auditReportService';
import { ApiError } from '../apiClient';
import { API_BASE_URL } from '../auth/authService';

test('uploads the selected PDF as an authenticated multipart file', async () => {
  await AsyncStorage.setItem('@bizflow_token', 'token');
  await AsyncStorage.setItem('@bizflow_business_id', '7');
  const append = jest.spyOn(FormData.prototype, 'append');
  const fetch = jest.spyOn(globalThis, 'fetch').mockResolvedValue({
    ok: true,
    status: 201,
    text: async () =>
      JSON.stringify({
        id: 'report-1',
        title: 'Audit',
        filename: 'Audit.pdf',
        source: 'pdf',
        createdAt: '2026-11-22T18:00:00Z',
      }),
  } as Response);

  try {
    await expect(
      auditReportService.upload({
        uri: 'content://reports/1',
        name: 'Audit.pdf',
      }),
    ).resolves.toMatchObject({ id: 'report-1', filename: 'Audit.pdf' });

    const [[url, options]] = fetch.mock.calls;
    expect(url).toBe(`${API_BASE_URL}/api/v1/audit/reports/pdf`);
    expect(options?.method).toBe('POST');
    expect(options?.headers).toEqual({
      Authorization: 'Bearer token',
      BUSINESS_ID: '7',
    });
    expect(options?.body).toBeInstanceOf(FormData);
    expect(append).toHaveBeenCalledWith('file', {
      uri: 'content://reports/1',
      name: 'Audit.pdf',
      type: 'application/pdf',
    });
  } finally {
    append.mockRestore();
    fetch.mockRestore();
  }
});

const originalFetch = globalThis.fetch;
const mockFetch = jest.fn();
const saved = {
  id: 'report-5',
  source: 'manual',
  title: 'Q3 audit',
  auditDate: '2026-09-01',
  auditor: 'KPMG',
  findings: null,
  amount: 1500.5,
  createdAt: '2026-10-20T12:00:00Z',
};

function respond(body: unknown, status = 200) {
  mockFetch.mockResolvedValueOnce({
    ok: status < 300,
    status,
    text: async () => JSON.stringify(body),
  });
}

beforeEach(async () => {
  mockFetch.mockReset();
  globalThis.fetch = mockFetch;
  await AsyncStorage.setItem('@bizflow_token', 'token');
  await AsyncStorage.setItem('@bizflow_business_id', '7');
});

afterEach(() => {
  globalThis.fetch = originalFetch;
});

const expected = {
  id: 'report-5',
  source: 'manual',
  title: 'Q3 audit',
  date: '01/09/2026',
  auditor: 'KPMG',
  findings: '',
  amount: '1500.50',
};

test('loads audit reports with JWT and business headers', async () => {
  respond([saved]);
  await expect(auditReportService.list()).resolves.toEqual([expected]);
  expect(mockFetch).toHaveBeenCalledWith(
    `${API_BASE_URL}/api/v1/audit/reports`,
    expect.objectContaining({
      headers: expect.objectContaining({
        Authorization: 'Bearer token',
        BUSINESS_ID: '7',
      }),
    }),
  );
});

test('posts manual details with an ISO date and optional fields as null', async () => {
  respond(saved, 201);
  await expect(
    auditReportService.createManual({
      title: ' Q3 audit ',
      date: '01/09/2026',
      auditor: 'KPMG',
      findings: ' ',
      amount: '1500.50',
    }),
  ).resolves.toEqual(expected);
  expect(mockFetch).toHaveBeenCalledWith(
    `${API_BASE_URL}/api/v1/audit/reports/manual`,
    expect.objectContaining({
      method: 'POST',
      body: JSON.stringify({
        title: 'Q3 audit',
        auditDate: '2026-09-01',
        auditor: 'KPMG',
        findings: null,
        amount: 1500.5,
      }),
    }),
  );
});

test('surfaces backend validation errors per field', async () => {
  respond(
    {
      code: 400,
      message: 'auditor: Auditor is required.',
      errors: { auditor: 'Auditor is required.' },
    },
    400,
  );
  const error = await auditReportService
    .createManual({ title: 'A', date: '01/09/2026', auditor: '', findings: '', amount: '' })
    .catch(e => e);
  expect(error).toBeInstanceOf(ApiError);
  expect(error.message).toBe('auditor: Auditor is required.');
  expect(error.fieldErrors).toEqual({ auditor: 'Auditor is required.' });
});

test('loads fields extracted from uploaded PDFs, leaving missing ones empty', async () => {
  respond([
    {
      id: 'report-1',
      source: 'pdf',
      title: 'Q3 Stock Audit',
      filename: 'scan_0042.pdf',
      createdAt: '2026-10-20T12:00:00Z',
      auditDate: '2026-09-30',
      auditor: 'Jane Doe',
      findings: null,
      amount: 1250,
    },
    {
      id: 'report-2',
      source: 'pdf',
      title: 'audit_q4',
      filename: 'audit_q4.pdf',
      createdAt: '2026-10-21T12:00:00Z',
      auditDate: null,
      auditor: null,
      findings: null,
      amount: null,
    },
  ]);
  await expect(auditReportService.list()).resolves.toEqual([
    {
      id: 'report-1',
      source: 'pdf',
      title: 'Q3 Stock Audit',
      filename: 'scan_0042.pdf',
      uploadedOn: '20/10/2026',
      date: '30/09/2026',
      auditor: 'Jane Doe',
      findings: '',
      amount: '1250.00',
    },
    {
      id: 'report-2',
      source: 'pdf',
      title: 'audit_q4',
      filename: 'audit_q4.pdf',
      uploadedOn: '21/10/2026',
      date: '',
      auditor: '',
      findings: '',
      amount: '',
    },
  ]);
});

test('rejects manual reports without their required fields', async () => {
  respond([{ ...saved, auditDate: null }]);
  await expect(auditReportService.list()).rejects.toThrow(
    'Invalid audit report returned by the server.',
  );
});

test('rejects malformed audit records', async () => {
  respond([{ ...saved, auditDate: '01/09/2026' }]);
  await expect(auditReportService.list()).rejects.toThrow(
    'Invalid audit report returned by the server.',
  );
});

test('deletes a report by id', async () => {
  mockFetch.mockResolvedValueOnce({ ok: true, status: 204, text: async () => '' });
  await expect(auditReportService.remove('report-5')).resolves.toBeUndefined();
  expect(mockFetch).toHaveBeenCalledWith(
    `${API_BASE_URL}/api/v1/audit/reports/report-5`,
    expect.objectContaining({ method: 'DELETE' }),
  );
});

test('treats an already deleted report as deleted', async () => {
  respond({ code: 404, message: 'Audit report not found.' }, 404);
  await expect(auditReportService.remove('report-5')).resolves.toBeUndefined();
});

test('surfaces other delete failures', async () => {
  respond({ code: 500, message: 'An unexpected error occurred' }, 500);
  await expect(auditReportService.remove('report-5')).rejects.toThrow(
    'An unexpected error occurred',
  );
});
