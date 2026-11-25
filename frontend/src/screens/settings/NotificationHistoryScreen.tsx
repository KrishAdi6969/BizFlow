import { useCallback, useEffect, useRef, useState } from 'react';
import {
  ActivityIndicator,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { Banner, FilterChip, Screen } from '../../components';
import { useAuth } from '../../context/AuthContext';
import { alertService, AppAlert } from '../../services/alertService';
import { fetchCategories, Option } from '../../services/inventoryService';
import { colors, radius, spacing } from '../../theme';
import { formatAlertTimestamp } from '../../utils/alertFormat';

const ISO_DATE_RE = /^\d{4}-\d{2}-\d{2}$/;
const HISTORY_PAGE_SIZE = 100;

type DatePreset = 'ALL' | '7D' | '30D' | 'CUSTOM';

/** Formats a Date as YYYY-MM-DD in UTC for backend LocalDate query params. */
function toIsoDate(date: Date): string {
  return date.toISOString().slice(0, 10);
}

/**
 * Full notification history screen accessible via Settings > Notifications.
 * Displays all alerts (including those older than 7 days or beyond the last 20)
 * with date-range and product-type (inventory category) filters.
 */
export function NotificationHistoryScreen() {
  const { token, businessId } = useAuth();

  const [alerts, setAlerts] = useState<AppAlert[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // Product type (inventory category) filter
  const [categories, setCategories] = useState<Option[]>([]);
  const [selectedCategoryId, setSelectedCategoryId] = useState<number | null>(
    null,
  );

  // Date range filter
  const [datePreset, setDatePreset] = useState<DatePreset>('ALL');
  const [fromInput, setFromInput] = useState('');
  const [toInput, setToInput] = useState('');
  const [appliedFrom, setAppliedFrom] = useState<string | undefined>(undefined);
  const [appliedTo, setAppliedTo] = useState<string | undefined>(undefined);
  const [dateError, setDateError] = useState<string | null>(null);

  const controllerRef = useRef<AbortController | null>(null);

  // Load business product categories once so users can filter alerts by product type.
  useEffect(() => {
    if (!token || !businessId) {
      return;
    }
    fetchCategories({ token, businessId: Number(businessId) })
      .then(list => setCategories(Array.isArray(list) ? list : []))
      .catch(() => {
        // Product type chips are optional; keep the history usable even if categories fail.
      });
  }, [token, businessId]);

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
          from: appliedFrom,
          to: appliedTo,
          inventoryCategoryId: selectedCategoryId ?? undefined,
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
  }, [appliedFrom, appliedTo, selectedCategoryId]);

  useEffect(() => {
    loadHistory();
    return () => {
      controllerRef.current?.abort();
    };
  }, [loadHistory]);

  const applyPreset = (preset: Exclude<DatePreset, 'CUSTOM'>) => {
    setDatePreset(preset);
    setDateError(null);
    if (preset === 'ALL') {
      setFromInput('');
      setToInput('');
      setAppliedFrom(undefined);
      setAppliedTo(undefined);
      return;
    }
    const today = new Date();
    const days = preset === '7D' ? 7 : 30;
    const start = new Date(today.getTime() - days * 24 * 60 * 60 * 1000);
    const fromStr = toIsoDate(start);
    const toStr = toIsoDate(today);
    setFromInput(fromStr);
    setToInput(toStr);
    setAppliedFrom(fromStr);
    setAppliedTo(toStr);
  };

  const applyCustomDateRange = () => {
    const trimmedFrom = fromInput.trim();
    const trimmedTo = toInput.trim();
    if (trimmedFrom && !ISO_DATE_RE.test(trimmedFrom)) {
      setDateError('From date must be YYYY-MM-DD.');
      return;
    }
    if (trimmedTo && !ISO_DATE_RE.test(trimmedTo)) {
      setDateError('To date must be YYYY-MM-DD.');
      return;
    }
    if (trimmedFrom && trimmedTo && trimmedFrom > trimmedTo) {
      setDateError('From date cannot be after To date.');
      return;
    }
    setDateError(null);
    setDatePreset(trimmedFrom || trimmedTo ? 'CUSTOM' : 'ALL');
    setAppliedFrom(trimmedFrom || undefined);
    setAppliedTo(trimmedTo || undefined);
  };

  const handleMarkRead = async (id: number) => {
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

  const handleMarkAllRead = async () => {
    try {
      await alertService.markAllAsRead();
      setAlerts(prev => prev.map(item => ({ ...item, read: true })));
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'Could not mark alerts as read.',
      );
    }
  };

  const unreadAlerts = alerts.filter(a => !a.read);
  const readAlerts = alerts.filter(a => a.read);

  return (
    <Screen title="Notifications">
      {/* Date range filter */}
      <View style={styles.filterBlock}>
        <Text style={styles.filterLabel}>Date range</Text>
        <View style={styles.chipRow}>
          <FilterChip
            title="All dates"
            selected={datePreset === 'ALL'}
            onPress={() => applyPreset('ALL')}
          />
          <FilterChip
            title="Last 7 days"
            selected={datePreset === '7D'}
            onPress={() => applyPreset('7D')}
          />
          <FilterChip
            title="Last 30 days"
            selected={datePreset === '30D'}
            onPress={() => applyPreset('30D')}
          />
        </View>
        <View style={styles.dateInputRow}>
          <TextInput
            testID="filter-from-date"
            style={styles.dateInput}
            placeholder="From (YYYY-MM-DD)"
            placeholderTextColor={colors.muted}
            value={fromInput}
            onChangeText={setFromInput}
            autoCapitalize="none"
          />
          <TextInput
            testID="filter-to-date"
            style={styles.dateInput}
            placeholder="To (YYYY-MM-DD)"
            placeholderTextColor={colors.muted}
            value={toInput}
            onChangeText={setToInput}
            autoCapitalize="none"
          />
          <Pressable
            testID="apply-date-filter"
            accessibilityRole="button"
            onPress={applyCustomDateRange}
            style={styles.applyButton}
          >
            <Text style={styles.applyButtonText}>Apply</Text>
          </Pressable>
        </View>
        {dateError ? <Text style={styles.dateError}>{dateError}</Text> : null}
      </View>

      {/* Product type filter */}
      {categories.length > 0 && (
        <View style={styles.filterBlock}>
          <Text style={styles.filterLabel}>Product type</Text>
          <ScrollView
            horizontal
            showsHorizontalScrollIndicator={false}
            contentContainerStyle={styles.chipRow}
          >
            <FilterChip
              title="All products"
              selected={selectedCategoryId === null}
              onPress={() => setSelectedCategoryId(null)}
            />
            {categories.map(cat => (
              <Pressable
                key={cat.id}
                testID={`product-type-chip-${cat.id}`}
                onPress={() =>
                  setSelectedCategoryId(prev =>
                    prev === cat.id ? null : cat.id,
                  )
                }
              >
                <FilterChip
                  title={cat.name}
                  selected={selectedCategoryId === cat.id}
                  onPress={() =>
                    setSelectedCategoryId(prev =>
                      prev === cat.id ? null : cat.id,
                    )
                  }
                />
              </Pressable>
            ))}
          </ScrollView>
        </View>
      )}

      {unreadAlerts.length > 0 && (
        <View style={styles.actionBar}>
          <Pressable
            testID="history-mark-all-read"
            accessibilityRole="button"
            onPress={handleMarkAllRead}
          >
            <Text style={styles.markAllText}>Mark all read</Text>
          </Pressable>
        </View>
      )}

      {error ? <Banner message={error} variant="error" /> : null}

      {loading ? (
        <ActivityIndicator color={colors.primary} style={styles.loader} />
      ) : alerts.length === 0 ? (
        <Text style={styles.emptyText}>
          No notifications match these filters.
        </Text>
      ) : (
        <View style={styles.list}>
          {unreadAlerts.length > 0 && (
            <View style={styles.section}>
              <Text style={styles.sectionHeader}>
                NEW ({unreadAlerts.length})
              </Text>
              {unreadAlerts.map(item => (
                <HistoryCard
                  key={item.id}
                  item={item}
                  onMarkRead={handleMarkRead}
                />
              ))}
            </View>
          )}
          {readAlerts.length > 0 && (
            <View style={styles.section}>
              <Text style={styles.sectionHeaderMuted}>EARLIER</Text>
              {readAlerts.map(item => (
                <HistoryCard key={item.id} item={item} />
              ))}
            </View>
          )}
        </View>
      )}
    </Screen>
  );
}

/** Renders a single notification row on the full history screen. */
function HistoryCard({
  item,
  onMarkRead,
}: {
  item: AppAlert;
  onMarkRead?: (id: number) => void;
}) {
  const isCritical = item.severity === 'CRITICAL';
  const isWarning = item.severity === 'WARNING';
  const isRead = item.read;

  const surface = isRead
    ? styles.readCard
    : isCritical
      ? styles.criticalCard
      : isWarning
        ? styles.warningCard
        : styles.infoCard;

  return (
    <View style={[styles.card, surface]}>
      <Text style={[styles.cardTitle, isRead && styles.readTitle]}>
        {item.title}
      </Text>
      <Text style={[styles.cardMessage, isRead && styles.readMessage]}>
        {item.message}
      </Text>
      <View style={styles.cardFooter}>
        <Text style={styles.cardMeta}>
          {item.category} · {formatAlertTimestamp(item.createdAt)}
        </Text>
        {!isRead && onMarkRead ? (
          <Pressable
            accessibilityRole="button"
            onPress={() => onMarkRead(item.id)}
          >
            <Text style={styles.markReadText}>Mark read</Text>
          </Pressable>
        ) : (
          <Text style={styles.readLabel}>Read</Text>
        )}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  filterBlock: {
    marginBottom: spacing.md,
    gap: spacing.xs,
  },
  filterLabel: {
    fontSize: 12,
    fontWeight: '600',
    color: colors.muted,
  },
  chipRow: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: spacing.xs,
  },
  dateInputRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.xs,
    marginTop: spacing.xs,
  },
  dateInput: {
    flex: 1,
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: radius,
    backgroundColor: colors.inputBackground,
    paddingHorizontal: spacing.sm,
    paddingVertical: spacing.xs,
    fontSize: 12,
    color: colors.text,
  },
  applyButton: {
    backgroundColor: colors.primary,
    borderRadius: radius,
    paddingHorizontal: spacing.md,
    paddingVertical: spacing.sm,
  },
  applyButtonText: {
    fontSize: 12,
    fontWeight: '600',
    color: colors.white,
  },
  dateError: {
    fontSize: 12,
    color: '#b91c1c',
  },
  actionBar: {
    alignItems: 'flex-end',
    marginBottom: spacing.sm,
  },
  markAllText: {
    fontSize: 12,
    fontWeight: '600',
    color: colors.primary,
  },
  loader: {
    marginVertical: spacing.xl,
  },
  emptyText: {
    fontSize: 13,
    color: colors.muted,
    textAlign: 'center',
    marginVertical: spacing.xl,
  },
  list: {
    gap: spacing.lg,
  },
  section: {
    gap: spacing.sm,
  },
  sectionHeader: {
    fontSize: 11,
    fontWeight: '700',
    letterSpacing: 0.8,
    color: colors.text,
  },
  sectionHeaderMuted: {
    fontSize: 11,
    fontWeight: '700',
    letterSpacing: 0.8,
    color: colors.muted,
  },
  card: {
    padding: spacing.md,
    borderRadius: radius,
  },
  criticalCard: {
    backgroundColor: '#fee2e2',
    borderLeftWidth: 3,
    borderLeftColor: '#dc2626',
  },
  warningCard: {
    backgroundColor: '#fef3c7',
    borderLeftWidth: 3,
    borderLeftColor: '#d97706',
  },
  infoCard: {
    backgroundColor: '#e6f4f1',
    borderLeftWidth: 3,
    borderLeftColor: colors.primary,
  },
  readCard: {
    backgroundColor: '#f9fafb',
    borderWidth: 1,
    borderColor: colors.border,
  },
  cardTitle: {
    fontSize: 13,
    fontWeight: '600',
    color: colors.text,
  },
  readTitle: {
    color: colors.muted,
    fontWeight: '500',
  },
  cardMessage: {
    fontSize: 12,
    color: '#4b5563',
    marginTop: 3,
  },
  readMessage: {
    color: '#9ca3af',
  },
  cardFooter: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    marginTop: spacing.xs,
  },
  cardMeta: {
    fontSize: 11,
    color: colors.muted,
  },
  markReadText: {
    fontSize: 11,
    fontWeight: '600',
    color: colors.primary,
  },
  readLabel: {
    fontSize: 11,
    color: '#9ca3af',
  },
});
