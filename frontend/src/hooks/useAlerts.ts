import { useCallback, useEffect, useRef, useState } from 'react';
import { AlertItem } from '../components/AlertsPanel';
import { alertService, AppAlert } from '../services/alertService';

/** Maps backend severity enum strings to the card visual style expected by AlertsPanel. */
function toAlertType(severity: AppAlert['severity']): AlertItem['type'] {
  if (severity === 'CRITICAL') {
    return 'critical';
  }
  if (severity === 'WARNING') {
    return 'warning';
  }
  return 'info';
}

/** Converts a backend AppAlert DTO into the presentation shape rendered by AlertsPanel. */
function toAlertItem(alert: AppAlert): AlertItem {
  return {
    id: String(alert.id),
    title: alert.title,
    message: alert.message,
    category: alert.category,
    type: toAlertType(alert.severity),
    createdAt: alert.createdAt,
    read: alert.read,
  };
}

const DRAWER_MAX_ALERTS = 20;
const SEVEN_DAYS_MS = 7 * 24 * 60 * 60 * 1000;

/**
 * Manages live application alerts state, unread count, and manual dismissal actions.
 * Keeps the homepage drawer scoped to the last 20 notifications within the past 7 days;
 * older alerts remain accessible in Settings > Notifications.
 */
export function useAlerts(autoFetch: boolean) {
  const [alerts, setAlerts] = useState<AlertItem[]>([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const listControllerRef = useRef<AbortController | null>(null);

  /** Refreshes the unread count used by the pulsating bell indicator. */
  const refreshUnreadCount = useCallback(async () => {
    try {
      const count = await alertService.getUnreadCount();
      setUnreadCount(count);
    } catch {
      // Keep the last known count so a transient network blip doesn't break the dashboard.
    }
  }, []);

  /** Fetches the full newest-first alert list for the drawer and syncs the unread count. */
  const loadAlerts = useCallback(async () => {
    listControllerRef.current?.abort();
    const controller = new AbortController();
    listControllerRef.current = controller;

    setLoading(true);
    setError(null);
    try {
      const since = new Date(Date.now() - SEVEN_DAYS_MS).toISOString();
      const data = await alertService.list(
        { size: DRAWER_MAX_ALERTS, since },
        controller.signal,
      );
      if (controller.signal.aborted) {
        return;
      }
      const mapped = data.map(toAlertItem);
      setAlerts(mapped);
    } catch (err) {
      if (controller.signal.aborted) {
        return;
      }
      setError(
        err instanceof Error
          ? err.message
          : 'Could not load alerts. Please try again.',
      );
    } finally {
      if (!controller.signal.aborted) {
        setLoading(false);
      }
    }
  }, []);

  /** Marks one alert as read on the backend and updates local drawer + badge state. */
  const markAsRead = useCallback(async (id: string) => {
    const numericId = Number(id);
    if (!Number.isFinite(numericId)) {
      return;
    }
    try {
      await alertService.markAsRead(numericId);
      setAlerts(prev =>
        prev.map(item => (item.id === id ? { ...item, read: true } : item)),
      );
      setUnreadCount(prev => Math.max(0, prev - 1));
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'Could not update alert status.',
      );
    }
  }, []);

  /** Marks all unread alerts as read on the backend and clears the bell indicator. */
  const markAllAsRead = useCallback(async () => {
    try {
      await alertService.markAllAsRead();
      setAlerts(prev => prev.map(item => ({ ...item, read: true })));
      setUnreadCount(0);
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'Could not mark alerts as read.',
      );
    }
  }, []);

  useEffect(() => {
    if (autoFetch) {
      refreshUnreadCount();
    }
    return () => {
      listControllerRef.current?.abort();
    };
  }, [autoFetch, refreshUnreadCount]);

  return {
    alerts,
    unreadCount,
    loading,
    error,
    refreshUnreadCount,
    loadAlerts,
    markAsRead,
    markAllAsRead,
  };
}
