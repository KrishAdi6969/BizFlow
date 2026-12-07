import { API_BASE_URL, authService } from '../auth/authService';
import { apiFetch, requestJson } from '../apiClient';

const session = jest.spyOn(authService, 'getStoredSession');
const authenticatedFetch = jest.spyOn(authService, 'authenticatedFetch');

function response(status: number, body = '') {
  return {
    status, ok: status >= 200 && status < 300,
    text: async () => body, json: async () => JSON.parse(body),
  } as Response;
}

beforeEach(() => {
  session.mockReset();
  authenticatedFetch.mockReset();
});
afterEach(() => jest.useRealTimers());

test('requires an authenticated session before making a request', async () => {
  session.mockResolvedValue({ token: null, businessId: null });
  await expect(apiFetch('/items')).rejects.toThrow('You are not signed in');
});

test.each([null, '7'])('sends auth and optional business headers for business %s', async businessId => {
  session.mockResolvedValue({ token: 'token', businessId });
  const fetch = jest.spyOn(globalThis, 'fetch').mockResolvedValue(response(200));
  try {
    await apiFetch('/items', { method: 'POST', headers: { Accept: 'application/json' } });
    expect(fetch).toHaveBeenCalledWith(`${API_BASE_URL}/items`, {
      method: 'POST',
      headers: {
        Accept: 'application/json', 'Content-Type': 'application/json', Authorization: 'Bearer token',
        ...(businessId ? { BUSINESS_ID: businessId } : {}),
      },
    });
  } finally {
    fetch.mockRestore();
  }
});

test.each([
  [401, '', 'Your session has expired'],
  [403, '', 'Your session has expired'],
  [400, '{"errorMessage":"Invalid amount"}', 'Invalid amount'],
  [502, 'bad gateway', 'Something went wrong'],
])('surfaces the HTTP %i failure from the legacy client', async (status, body, message) => {
  session.mockResolvedValue({ token: 'token', businessId: null });
  const fetch = jest.spyOn(globalThis, 'fetch').mockResolvedValue(response(status, body));
  try {
    await expect(apiFetch('/items')).rejects.toThrow(message);
  } finally {
    fetch.mockRestore();
  }
});

test.each([
  [400, '{"errorMessage":"Bad fields","errors":{"title":"Required","other":42}}', 'Bad fields', { title: 'Required' }],
  [400, '{"message":"Bad amount","errors":"invalid format"}', 'Bad amount', {}],
  [401, '', 'Access denied', {}],
  [403, '{}', 'Access denied', {}],
  [500, 'bad gateway', 'The server could not complete the request', {}],
])('reports HTTP %i with structured field errors', async (status, body, message, fieldErrors) => {
  authenticatedFetch.mockResolvedValue(response(status, body));
  await expect(requestJson('/items')).rejects.toMatchObject({
    name: 'ApiError', status, message: expect.stringContaining(message), fieldErrors,
  });
});

test.each([['', null], ['not json', null], ['{"ok":true}', { ok: true }]])(
  'parses a successful body %s', async (body, expected) => {
    authenticatedFetch.mockResolvedValue(response(200, body));
    await expect(requestJson('/items')).resolves.toEqual(expected);
  },
);

test.each([new TypeError('network'), new Error('Unexpected')])('handles transport failure %s', async error => {
  authenticatedFetch.mockRejectedValue(error);
  await expect(requestJson('/items')).rejects.toThrow(error instanceof TypeError ? 'Cannot reach the server' : 'Unexpected');
});

test.each(['already aborted', 'caller aborts', 'timeout'])('interrupts the request when %s', async mode => {
  jest.useFakeTimers();
  const caller = new AbortController();
  if (mode === 'already aborted') caller.abort();
  authenticatedFetch.mockImplementation(async (_path, options) => {
    const signal = options?.signal;
    if (signal?.aborted) throw new Error('aborted');
    return new Promise((_resolve, reject) => {
      signal?.addEventListener('abort', () => reject(new Error('aborted')));
    });
  });
  const request = requestJson('/items', { signal: caller.signal, timeoutMs: 100 });
  if (mode === 'caller aborts') caller.abort();
  if (mode === 'timeout') jest.advanceTimersByTime(100);
  await expect(request).rejects.toThrow('The request was interrupted or timed out');
});
