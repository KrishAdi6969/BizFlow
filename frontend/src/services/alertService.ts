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

export type AlertListFilters = {
  page?: number;
  size?: number;
  /** ISO-8601 UTC timestamp cutoff (e.g. 7 days ago for the homepage drawer). */
  since?: string;
  /** Calendar start date (YYYY-MM-DD, inclusive). */
  from?: string;
  /** Calendar end date (YYYY-MM-DD, inclusive). */
  to?: string;
  category?: AlertCategory;
  /** Filters inventory alerts to items belonging to a specific product category. */
  inventoryCategoryId?: number;
};

const ALERTS_ROOT = '/api/v1/alerts';

function buildAlertsUrl(filters?: AlertListFilters): string {
  if (!filters) {
    return ALERTS_ROOT;
  }
  const params: string[] = [];
  const entries: Array<[string, string | number | undefined]> = [
    ['page', filters.page],
    ['size', filters.size],
    ['since', filters.since],
    ['from', filters.from],
    ['to', filters.to],
    ['category', filters.category],
    ['inventoryCategoryId', filters.inventoryCategoryId],
  ];
  for (const [key, value] of entries) {
    if (value !== undefined && value !== '') {
      params.push(`${encodeURIComponent(key)}=${encodeURIComponent(String(value))}`);
    }
  }
  return params.length > 0 ? `${ALERTS_ROOT}?${params.join('&')}` : ALERTS_ROOT;
}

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
  /** Fetches the business's alerts newest-first with optional date/category/product filters. */
  async list(
    filtersOrSignal?: AlertListFilters | AbortSignal,
    signal?: AbortSignal,
  ): Promise<AppAlert[]> {
    const isSignal =
      filtersOrSignal !== undefined &&
      typeof filtersOrSignal === 'object' &&
      'aborted' in filtersOrSignal;
    const filters = isSignal ? undefined : (filtersOrSignal as AlertListFilters | undefined);
    const effectiveSignal = isSignal ? (filtersOrSignal as AbortSignal) : signal;

    const data = await requestJson(buildAlertsUrl(filters), {
      signal: effectiveSignal,
    });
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
