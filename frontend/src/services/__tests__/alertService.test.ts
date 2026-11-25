import AsyncStorage from '@react-native-async-storage/async-storage';
import { alertService } from '../alertService';
import { API_BASE_URL } from '../authService';

const originalFetch = globalThis.fetch;
const mockFetch = jest.fn();

const sampleAlert = {
  id: 10,
  category: 'INVENTORY',
  severity: 'WARNING',
  title: 'Low stock: Flour',
  message: 'Flour is down to 3 (minimum: 5).',
  referenceType: 'INVENTORY_ITEM',
  referenceId: 42,
  createdAt: '2026-11-22T18:00:00Z',
  read: false,
};

function respond(body: unknown, status = 200) {
  mockFetch.mockResolvedValueOnce({
    ok: status < 300,
    status,
    text: async () => (body === null ? '' : JSON.stringify(body)),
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

// Checks that list() sends JWT + BUSINESS_ID headers and returns validated alert objects.
test('loads business alerts using stored JWT and business headers', async () => {
  respond([sampleAlert]);

  await expect(alertService.list()).resolves.toEqual([sampleAlert]);
  expect(mockFetch).toHaveBeenCalledWith(
    `${API_BASE_URL}/api/v1/alerts`,
    expect.objectContaining({
      headers: expect.objectContaining({
        Authorization: 'Bearer token',
        BUSINESS_ID: '7',
      }),
    }),
  );
});

// Checks that getUnreadCount() parses the numeric unreadCount field.
test('loads unread alert count from the backend', async () => {
  respond({ unreadCount: 3 });

  await expect(alertService.getUnreadCount()).resolves.toBe(3);
  expect(mockFetch).toHaveBeenCalledWith(
    `${API_BASE_URL}/api/v1/alerts/unread-count`,
    expect.any(Object),
  );
});

// Checks that markAsRead() sends PATCH and handles empty 204 No Content responses.
test('marks a single alert as read via PATCH', async () => {
  respond(null, 204);

  await expect(alertService.markAsRead(10)).resolves.toBeUndefined();
  expect(mockFetch).toHaveBeenCalledWith(
    `${API_BASE_URL}/api/v1/alerts/10/read`,
    expect.objectContaining({ method: 'PATCH' }),
  );
});

// Checks that markAllAsRead() sends PATCH to /read-all and handles 204 No Content.
test('marks all alerts as read via PATCH', async () => {
  respond(null, 204);

  await expect(alertService.markAllAsRead()).resolves.toBeUndefined();
  expect(mockFetch).toHaveBeenCalledWith(
    `${API_BASE_URL}/api/v1/alerts/read-all`,
    expect.objectContaining({ method: 'PATCH' }),
  );
});

// Ensures malformed API payloads fail loudly instead of silently rendering broken cards.
test('rejects malformed alert and unread-count responses', async () => {
  respond([{ ...sampleAlert, severity: 'UNKNOWN_LEVEL' }]);
  await expect(alertService.list()).rejects.toThrow('Invalid alert API response');

  respond({ unreadCount: -1 });
  await expect(alertService.getUnreadCount()).rejects.toThrow('Invalid unread alert count');
});
