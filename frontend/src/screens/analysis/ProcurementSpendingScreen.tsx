import { useMemo, useState } from 'react';
import { ScrollView, StyleSheet, Text, View } from 'react-native';
import { Banner, Button, Description, FilterChip, Screen, TextField } from '../../components';
import { colors, fontSize, radius, spacing } from '../../theme';
import {
  addDays,
  breakdownBy,
  Breakdown,
  DateRange,
  formatChange,
  formatCurrency,
  formatDate,
  GroupBy,
  groupSpending,
  inRange,
  parseIsoDate,
  percentChange,
  previousPeriod,
  startOfDay,
  sumAmounts,
  toIsoDate,
  validateRange,
} from '../../utils/procurementAnalytics';
import { buildMockPurchases } from './procurementMockData';

type Preset = '7d' | '30d' | '90d' | '12m' | 'custom';

const PRESETS: { key: Preset; title: string; days: number }[] = [
  { key: '7d', title: 'Last 7 days', days: 7 },
  { key: '30d', title: 'Last 30 days', days: 30 },
  { key: '90d', title: 'Last 90 days', days: 90 },
  { key: '12m', title: 'Last 12 months', days: 365 },
];

const GROUPS: { key: GroupBy; title: string }[] = [
  { key: 'day', title: 'Day' },
  { key: 'week', title: 'Week' },
  { key: 'month', title: 'Month' },
];

const CHART_HEIGHT = 140;

function presetRange(days: number, today: Date): DateRange {
  const end = startOfDay(today);
  return { start: addDays(end, -(days - 1)), end };
}

type Props = {
  /** Injectable for tests; defaults to the current date. */
  today?: Date;
};

/**
 * Procurement spending analysis (static preview with placeholder data).
 *
 * Lets a manager pick a date range, see total procurement spend, group it by
 * day / week / month, break it down by supplier and inventory category, and
 * compare each figure against the previous equivalent period.
 */
export function ProcurementSpendingScreen({ today: todayProp }: Props) {
  const today = useMemo(() => startOfDay(todayProp ?? new Date()), [todayProp]);
  const purchases = useMemo(() => buildMockPurchases(today), [today]);

  const [preset, setPreset] = useState<Preset>('30d');
  const [range, setRange] = useState<DateRange>(() => presetRange(30, today));
  const [groupBy, setGroupBy] = useState<GroupBy>('day');

  const [startText, setStartText] = useState(toIsoDate(range.start));
  const [endText, setEndText] = useState(toIsoDate(range.end));
  const [rangeError, setRangeError] = useState('');

  const choosePreset = (key: Preset) => {
    setPreset(key);
    setRangeError('');
    const match = PRESETS.find(p => p.key === key);
    if (!match) return; // "Custom" just reveals the date inputs
    const next = presetRange(match.days, today);
    setRange(next);
    setStartText(toIsoDate(next.start));
    setEndText(toIsoDate(next.end));
    if (match.days > 120) setGroupBy('month');
    else if (match.days <= 7) setGroupBy('day');
  };

  const applyCustomRange = () => {
    const error = validateRange(startText, endText, today);
    if (error) {
      setRangeError(error);
      return;
    }
    setRangeError('');
    setRange({ start: parseIsoDate(startText)!, end: parseIsoDate(endText)! });
  };

  const stats = useMemo(() => {
    const prevRange = previousPeriod(range);
    const current = inRange(purchases, range);
    const previous = inRange(purchases, prevRange);
    const total = sumAmounts(current);
    const prevTotal = sumAmounts(previous);
    return {
      prevRange,
      total,
      prevTotal,
      change: percentChange(total, prevTotal),
      orders: current.length,
      buckets: groupSpending(purchases, range, groupBy),
      suppliers: breakdownBy('supplier', current, previous),
      categories: breakdownBy('category', current, previous),
    };
  }, [purchases, range, groupBy]);

  const peak = Math.max(0, ...stats.buckets.map(b => b.total));
  const maxBucket = Math.max(1, peak);
  // Avoid crowding the x-axis: label roughly every 7th bar on long daily views.
  const labelEvery = Math.max(1, Math.ceil(stats.buckets.length / 8));

  return (
    <Screen title="Procurement Spending">
      <Description>
        Track purchasing costs over time and spot spending trends by supplier and category.
      </Description>

      {/* Date range */}
      <Text style={styles.sectionTitle}>Date range</Text>
      <View style={styles.chips}>
        {PRESETS.map(p => (
          <FilterChip
            key={p.key}
            title={p.title}
            selected={preset === p.key}
            onPress={() => choosePreset(p.key)}
          />
        ))}
        <FilterChip
          title="Custom"
          selected={preset === 'custom'}
          onPress={() => choosePreset('custom')}
        />
      </View>

      {preset === 'custom' ? (
        <View style={styles.custom}>
          <View style={styles.dateRow}>
            <View style={styles.flex}>
              <TextField
                label="Start date"
                placeholder="YYYY-MM-DD"
                value={startText}
                onChangeText={setStartText}
                keyboardType="numbers-and-punctuation"
              />
            </View>
            <View style={styles.flex}>
              <TextField
                label="End date"
                placeholder="YYYY-MM-DD"
                value={endText}
                onChangeText={setEndText}
                keyboardType="numbers-and-punctuation"
              />
            </View>
          </View>
          {rangeError ? <Banner message={rangeError} variant="error" /> : null}
          <Button title="Apply range" onPress={applyCustomRange} />
        </View>
      ) : null}

      {/* Total + comparison */}
      <View style={styles.card} accessible accessibilityLabel="Total procurement spending">
        <Text style={styles.cardLabel}>Total procurement spending</Text>
        <Text style={styles.total}>{formatCurrency(stats.total)}</Text>
        <Text style={styles.cardMuted}>
          {formatDate(range.start)} – {formatDate(range.end)} · {stats.orders}{' '}
          {stats.orders === 1 ? 'purchase' : 'purchases'}
        </Text>

        <View style={styles.divider} />

        <View style={styles.compareRow}>
          <View style={styles.flex}>
            <Text style={styles.cardLabel}>Previous period</Text>
            <Text style={styles.compareValue}>{formatCurrency(stats.prevTotal)}</Text>
            <Text style={styles.cardMuted}>
              {formatDate(stats.prevRange.start)} – {formatDate(stats.prevRange.end)}
            </Text>
          </View>
          <ChangeBadge change={stats.change} />
        </View>
      </View>

      {/* Spending over time */}
      <Text style={styles.sectionTitle}>Spending over time</Text>
      <View style={styles.chips}>
        {GROUPS.map(g => (
          <FilterChip
            key={g.key}
            title={g.title}
            selected={groupBy === g.key}
            onPress={() => setGroupBy(g.key)}
          />
        ))}
      </View>

      <View style={styles.card}>
        <ScrollView horizontal showsHorizontalScrollIndicator={false}>
          <View style={styles.chart}>
            {stats.buckets.map((b, i) => (
              <View
                key={b.key}
                style={styles.barColumn}
                accessible
                accessibilityLabel={`${b.label}: ${formatCurrency(b.total)}`}
              >
                <View style={styles.barTrack}>
                  <View
                    style={[
                      styles.bar,
                      { height: Math.max(2, (b.total / maxBucket) * CHART_HEIGHT) },
                    ]}
                  />
                </View>
                <Text style={styles.barLabel} numberOfLines={1}>
                  {i % labelEvery === 0 ? b.label : ''}
                </Text>
              </View>
            ))}
          </View>
        </ScrollView>
        <Text style={styles.cardMuted}>
          Peak {groupBy}: {formatCurrency(peak)} · Average{' '}
          {formatCurrency(stats.total / Math.max(1, stats.buckets.length))} per {groupBy}
        </Text>
      </View>

      {/* Breakdowns */}
      <Text style={styles.sectionTitle}>By supplier</Text>
      <BreakdownList rows={stats.suppliers} />

      <Text style={styles.sectionTitle}>By inventory category</Text>
      <BreakdownList rows={stats.categories} />

      <Text style={styles.footnote}>
        Changes compare against the previous period of the same length. Showing sample
        data until reporting is connected.
      </Text>
    </Screen>
  );
}

/** Up = spending increased (shown in warning color); down = decreased (teal). */
function ChangeBadge({ change }: { change: number | null }) {
  const up = change !== null && change > 0;
  const down = change !== null && change < 0;
  return (
    <View
      style={[styles.badge, up && styles.badgeUp, down && styles.badgeDown]}
      accessible
      accessibilityLabel={`Change vs previous period ${formatChange(change)}`}
    >
      <Text style={[styles.badgeText, up && styles.badgeTextUp, down && styles.badgeTextDown]}>
        {up ? '▲ ' : down ? '▼ ' : ''}
        {formatChange(change)}
      </Text>
    </View>
  );
}

function BreakdownList({ rows }: { rows: Breakdown[] }) {
  if (rows.length === 0) {
    return <Text style={styles.empty}>No purchases in this period.</Text>;
  }
  return (
    <View style={styles.card}>
      {rows.map((row, i) => (
        <View key={row.name} style={[styles.breakdownRow, i > 0 && styles.breakdownBorder]}>
          <View style={styles.breakdownHeader}>
            <Text style={styles.breakdownName} numberOfLines={1}>
              {row.name}
            </Text>
            <Text style={styles.breakdownValue}>{formatCurrency(row.total)}</Text>
          </View>
          <View style={styles.shareTrack}>
            <View style={[styles.shareFill, { width: `${Math.round(row.share * 100)}%` }]} />
          </View>
          <View style={styles.breakdownHeader}>
            <Text style={styles.cardMuted}>{Math.round(row.share * 100)}% of total</Text>
            <ChangeBadge change={row.change} />
          </View>
        </View>
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  flex: { flex: 1 },
  sectionTitle: {
    fontSize: 16,
    fontWeight: '600',
    color: colors.text,
    marginTop: spacing.lg,
    marginBottom: spacing.sm,
  },
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm, marginBottom: spacing.md },
  custom: { marginBottom: spacing.sm },
  dateRow: { flexDirection: 'row', gap: spacing.md },
  card: {
    backgroundColor: colors.inputBackground,
    borderRadius: radius,
    borderWidth: 1,
    borderColor: colors.border,
    padding: spacing.lg,
    marginTop: spacing.sm,
  },
  cardLabel: { fontSize: fontSize.small, fontWeight: '500', color: colors.muted },
  cardMuted: { fontSize: fontSize.small, color: colors.muted, marginTop: spacing.xs },
  total: { fontSize: 28, fontWeight: '700', color: colors.text, marginTop: spacing.xs },
  divider: { height: 1, backgroundColor: colors.border, marginVertical: spacing.md },
  compareRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
  compareValue: {
    fontSize: fontSize.button,
    fontWeight: '600',
    color: colors.text,
    marginTop: 2,
  },
  badge: {
    paddingHorizontal: spacing.sm,
    paddingVertical: 2,
    borderRadius: 12,
    backgroundColor: colors.white,
    borderWidth: 1,
    borderColor: colors.border,
  },
  badgeUp: { backgroundColor: colors.warningLight, borderColor: colors.warningLight },
  badgeDown: { backgroundColor: colors.primaryLight, borderColor: colors.primaryLight },
  badgeText: { fontSize: fontSize.small, fontWeight: '600', color: colors.muted },
  badgeTextUp: { color: colors.warning },
  badgeTextDown: { color: colors.primary },
  chart: { flexDirection: 'row', alignItems: 'flex-end', gap: 4, minHeight: CHART_HEIGHT + 20 },
  barColumn: { width: 22, alignItems: 'center' },
  barTrack: { height: CHART_HEIGHT, justifyContent: 'flex-end' },
  bar: { width: 14, borderRadius: 3, backgroundColor: colors.primary },
  barLabel: { width: 48, fontSize: 9, color: colors.muted, textAlign: 'center', marginTop: 4 },
  breakdownRow: { paddingVertical: spacing.sm },
  breakdownBorder: { borderTopWidth: 1, borderTopColor: colors.border },
  breakdownHeader: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    gap: spacing.sm,
  },
  breakdownName: { flex: 1, fontSize: fontSize.body, fontWeight: '500', color: colors.text },
  breakdownValue: { fontSize: fontSize.body, fontWeight: '600', color: colors.text },
  shareTrack: {
    height: 6,
    borderRadius: 3,
    backgroundColor: colors.white,
    marginTop: spacing.sm,
    overflow: 'hidden',
  },
  shareFill: { height: 6, borderRadius: 3, backgroundColor: colors.primary },
  empty: { color: colors.muted, textAlign: 'center', marginVertical: spacing.lg },
  footnote: {
    fontSize: fontSize.small,
    color: colors.muted,
    marginTop: spacing.xl,
    marginBottom: spacing.lg,
  },
});
