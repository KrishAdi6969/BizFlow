import { API_BASE_URL, authService } from './auth/authService';

/**
 * Shared HTTP client for the BizFlow Spring Boot backend.
 *
 * Uses the session saved by `authService.login` and adds the `Authorization` and
 * `BUSINESS_ID` headers required by the backend's JwtFilter.
 */
export async function apiFetch(
  path: string,
  init: RequestInit = {},
): Promise<Response> {
  const { token, businessId } = await authService.getStoredSession();
  if (!token) {
    throw new Error('You are not signed in. Please log in again.');
  }
  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...init,
    headers: {
      'Content-Type': 'application/json',
      ...init.headers,
      Authorization: `Bearer ${token}`,
      ...(businessId ? { BUSINESS_ID: businessId } : {}),
    },
  });
  if (response.status === 401 || response.status === 403) {
    throw new Error('Your session has expired. Please log in again.');
  }
  if (!response.ok) {
    // Backend errors use ErrorResponse: { errorCode, errorMessage, timestamp }
    const body = await response.json().catch(() => null);
    throw new Error(
      body?.errorMessage ?? 'Something went wrong. Please try again.',
    );
  }
  return response;
}

export async function requestJson(
  path: string,
  { timeoutMs = 15000, ...options }: RequestInit & { timeoutMs?: number } = {},
): Promise<unknown> {
  const controller = new AbortController();
  const abort = () => controller.abort();
  options.signal?.addEventListener('abort', abort);
  if (options.signal?.aborted) {
    abort();
  }
  const timeout = setTimeout(abort, timeoutMs);
  try {
    let response: Response;
    let responseText: string;
    // Only transport errors belong here; HTTP errors are handled below.
    try {
      response = await authService.authenticatedFetch(path, {
        ...options,
        signal: controller.signal,
      });
      responseText = await response.text();
    } catch (error) {
      if (controller.signal.aborted) {
        throw new Error(
          'The request was interrupted or timed out. Please try again.',
        );
      }
      if (error instanceof TypeError) {
        throw new Error(
          'Cannot reach the server. Check your connection and try again.',
        );
      }
      throw error;
    }
    let data: unknown;
    try {
      data = responseText ? JSON.parse(responseText) : null;
    } catch {
      data = null;
    }
    if (!response.ok) {
      const message =
        data &&
        typeof data === 'object' &&
        'errorMessage' in data &&
        typeof data.errorMessage === 'string'
          ? data.errorMessage
          : undefined;
      throw new Error(
        message ||
          (response.status === 401 || response.status === 403
            ? 'Access denied. Sign out and log in again with a business account.'
            : 'The server could not complete the request. Please try again.'),
      );
    }
    return data;
  } finally {
    clearTimeout(timeout);
    options.signal?.removeEventListener('abort', abort);
  }
}
