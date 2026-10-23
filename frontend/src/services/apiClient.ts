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
