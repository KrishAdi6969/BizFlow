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

/**
 * HTTP error from the backend. `fieldErrors` holds the per-field validation messages that
 * the backend's ErrorResponse sends in `errors` for a 400 (e.g. `{ title: 'Required' }`).
 */
export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
    readonly fieldErrors: Record<string, string> = {},
  ) {
    super(message);
    this.name = 'ApiError';
  }
}

function fieldErrorsOf(value: unknown): Record<string, string> {
  if (!value || typeof value !== 'object') {
    return {};
  }
  return Object.fromEntries(
    Object.entries(value).filter(
      (entry): entry is [string, string] => typeof entry[1] === 'string',
    ),
  );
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
      const body: Record<string, unknown> =
        data && typeof data === 'object' ? (data as Record<string, unknown>) : {};
      const message =
        typeof body.errorMessage === 'string'
          ? body.errorMessage
          : typeof body.message === 'string'
            ? body.message
            : undefined;
      throw new ApiError(
        message ||
          (response.status === 401 || response.status === 403
            ? 'Access denied. Sign out and log in again with a business account.'
            : 'The server could not complete the request. Please try again.'),
        response.status,
        fieldErrorsOf(body.errors),
      );
    }
    return data;
  } finally {
    clearTimeout(timeout);
    options.signal?.removeEventListener('abort', abort);
  }
}
