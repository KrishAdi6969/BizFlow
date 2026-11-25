import AsyncStorage from '@react-native-async-storage/async-storage';
import { auditReportService } from '../auditReportService';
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
