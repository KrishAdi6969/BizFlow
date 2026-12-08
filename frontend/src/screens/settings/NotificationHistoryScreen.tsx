import { useState } from 'react';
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
import { useCategoryOptions } from '../../hooks/useCategoryOptions';
import { useDateRangeFilter } from '../../hooks/useDateRangeFilter';
import { useNotificationHistory } from '../../hooks/useNotificationHistory';
import { useResponsive } from '../../hooks/useResponsive';
import { colors, radius, spacing } from '../../theme';
import { NotificationHistoryCard } from './NotificationHistoryCard';

/**
 * Full notification history screen accessible via Settings > Notifications.
 * Displays all alerts (including those older than 7 days or beyond the last 20)
 * with date-range and product-type (inventory category) filters.
 */
export function NotificationHistoryScreen() {
  const { isTablet } = useResponsive();
  // Product type (inventory category) filter
  const categories = useCategoryOptions();
  const [selectedCategoryId, setSelectedCategoryId] = useState<number | null>(
    null,
  );

  // Date range filter
  const {
    datePreset,
    fromInput,
    toInput,
    appliedFrom,
    appliedTo,
    dateError,
    setFromInput,
    setToInput,
    applyPreset,
    applyCustomDateRange,
  } = useDateRangeFilter();

  const { alerts, loading, error, markRead, markAllRead } =
    useNotificationHistory({
      from: appliedFrom,
      to: appliedTo,
      inventoryCategoryId: selectedCategoryId,
    });

  const unreadAlerts = alerts.filter(a => !a.read);
  const readAlerts = alerts.filter(a => a.read);

  const notificationList = loading ? (
    <ActivityIndicator color={colors.primary} style={styles.loader} />
  ) : alerts.length === 0 ? (
    <Text style={styles.emptyText}>No notifications match these filters.</Text>
  ) : (
    <View style={styles.list}>
      {unreadAlerts.length > 0 && (
        <View style={styles.section}>
          <Text style={styles.sectionHeader}>
            NEW ({unreadAlerts.length})
          </Text>
          {unreadAlerts.map(item => (
            <NotificationHistoryCard
              key={item.id}
              item={item}
              onMarkRead={markRead}
            />
          ))}
        </View>
      )}
      {readAlerts.length > 0 && (
        <View style={styles.section}>
          <Text style={styles.sectionHeaderMuted}>EARLIER</Text>
          {readAlerts.map(item => (
            <NotificationHistoryCard key={item.id} item={item} />
          ))}
        </View>
      )}
    </View>
  );

  return (
    /* On tablets, pin the filter controls at the top and scroll only the notification list */
    <Screen title="Notifications" scroll={!isTablet}>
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
            onPress={markAllRead}
          >
            <Text style={styles.markAllText}>Mark all read</Text>
          </Pressable>
        </View>
      )}

      {error ? <Banner message={error} variant="error" /> : null}

      {isTablet ? (
        <ScrollView
          style={styles.listScroll}
          contentContainerStyle={styles.listScrollContent}
          keyboardShouldPersistTaps="handled"
        >
          {notificationList}
        </ScrollView>
      ) : (
        notificationList
      )}
    </Screen>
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
    color: colors.errorText,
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
  listScroll: {
    flex: 1,
  },
  listScrollContent: {
    paddingBottom: spacing.md,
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
});
