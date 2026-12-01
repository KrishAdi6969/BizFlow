import { useCallback, useEffect, useRef, useState } from 'react';
import { alertService, AppAlert } from '../services/alertService';

const HISTORY_PAGE_SIZE = 100;

export type NotificationHistoryFilters = {
  from?: string;
  to?: string;
  inventoryCategoryId: number | null;
};

/**
 * Loads the full alert history for the given filters, re-querying whenever a
 * filter changes and aborting any in-flight request, and exposes optimistic
 * mark-as-read actions. Errors from loading or marking share one message.
 */
export function useNotificationHistory({
  from,
  to,
  inventoryCategoryId,
}: NotificationHistoryFilters) {
  const [alerts, setAlerts] = useState<AppAlert[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const controllerRef = useRef<AbortController | null>(null);

  const loadHistory = useCallback(async () => {
    controllerRef.current?.abort();
    const controller = new AbortController();
    controllerRef.current = controller;

    setLoading(true);
    setError(null);
    try {
      const data = await alertService.list(
        {
          size: HISTORY_PAGE_SIZE,
          from,
          to,
          inventoryCategoryId: inventoryCategoryId ?? undefined,
        },
        controller.signal,
      );
      if (!controller.signal.aborted) {
        setAlerts(data);
      }
    } catch (err) {
      if (!controller.signal.aborted) {
        setError(
          err instanceof Error
            ? err.message
            : 'Could not load notifications. Please try again.',
        );
      }
    } finally {
      if (!controller.signal.aborted) {
        setLoading(false);
      }
    }
  }, [from, to, inventoryCategoryId]);

  useEffect(() => {
    loadHistory();
    return () => {
      controllerRef.current?.abort();
    };
  }, [loadHistory]);

  const markRead = async (id: number) => {
    try {
      await alertService.markAsRead(id);
      setAlerts(prev =>
        prev.map(item => (item.id === id ? { ...item, read: true } : item)),
      );
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'Could not mark alert as read.',
      );
    }
  };

  const markAllRead = async () => {
    try {
      await alertService.markAllAsRead();
      setAlerts(prev => prev.map(item => ({ ...item, read: true })));
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'Could not mark alerts as read.',
      );
    }
  };

  return { alerts, loading, error, markRead, markAllRead };
}
