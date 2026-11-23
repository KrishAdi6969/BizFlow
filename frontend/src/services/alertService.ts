import { requestJson } from './apiClient';

export type AlertCategory =
  | 'INVENTORY'
  | 'COMPLIANCE'
  | 'EXPENSE'
  | 'ANOMALY'
  | 'SYSTEM';

export type AlertSeverity = 'INFO' | 'WARNING' | 'CRITICAL';

export type AppAlert = {
  id: number;
  category: AlertCategory;
  severity: AlertSeverity;
  title: string;
  message: string;
  referenceType: string | null;
  referenceId: number | null;
  createdAt: string;
  read: boolean;
};

const ALERTS_ROOT = '/api/v1/alerts';

const VALID_CATEGORIES = new Set<AlertCategory>([
  'INVENTORY',
  'COMPLIANCE',
  'EXPENSE',
  'ANOMALY',
  'SYSTEM',
]);

const VALID_SEVERITIES = new Set<AlertSeverity>([
  'INFO',
  'WARNING',
  'CRITICAL',
]);

/** Validates an unknown JSON object from the backend before treating it as an AppAlert. */
function parseAlert(value: unknown): AppAlert {
  if (!value || typeof value !== 'object') {
    throw new Error('Invalid alert API response. Please try again.');
  }
  const record = value as Record<string, unknown>;
  if (
    typeof record.id !== 'number' ||
    typeof record.category !== 'string' ||
    !VALID_CATEGORIES.has(record.category as AlertCategory) ||
    typeof record.severity !== 'string' ||
    !VALID_SEVERITIES.has(record.severity as AlertSeverity) ||
    typeof record.title !== 'string' ||
    typeof record.message !== 'string' ||
    typeof record.createdAt !== 'string' ||
    typeof record.read !== 'boolean'
  ) {
    throw new Error('Invalid alert API response. Please try again.');
  }

  return {
    id: record.id,
    category: record.category as AlertCategory,
    severity: record.severity as AlertSeverity,
    title: record.title,
    message: record.message,
    referenceType:
      typeof record.referenceType === 'string' ? record.referenceType : null,
    referenceId:
      typeof record.referenceId === 'number' ? record.referenceId : null,
    createdAt: record.createdAt,
    read: record.read,
  };
}

/** Client for fetching and dismissing business alerts from the Spring Boot API. */
export const alertService = {
  /** Fetches the business's alerts newest-first with per-user read flags. */
  async list(signal?: AbortSignal): Promise<AppAlert[]> {
    const data = await requestJson(ALERTS_ROOT, { signal });
    if (!Array.isArray(data)) {
      throw new Error('Invalid alert API list.');
    }
    return data.map(parseAlert);
  },

  /** Fetches the number of unread alerts for the signed-in user. */
  async getUnreadCount(signal?: AbortSignal): Promise<number> {
    const data = await requestJson(`${ALERTS_ROOT}/unread-count`, { signal });
    if (
      !data ||
      typeof data !== 'object' ||
      !('unreadCount' in data) ||
      typeof data.unreadCount !== 'number' ||
      !Number.isFinite(data.unreadCount) ||
      data.unreadCount < 0
    ) {
      throw new Error('Invalid unread alert count response.');
    }
    return data.unreadCount;
  },

  /** Marks a single alert as read for the signed-in user. */
  async markAsRead(alertId: number): Promise<void> {
    await requestJson(`${ALERTS_ROOT}/${alertId}/read`, { method: 'PATCH' });
  },

  /** Marks all unread alerts in the user's business as read. */
  async markAllAsRead(): Promise<void> {
    await requestJson(`${ALERTS_ROOT}/read-all`, { method: 'PATCH' });
  },
};
