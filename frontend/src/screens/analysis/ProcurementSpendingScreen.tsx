import { useCallback, useMemo, useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import {
  Banner,
  BarChart,
  Button,
  ChartCard,
  FilterChip,
  Screen,
  SelectField,
  TextField,
} from '../../components';
import { ApiLoadState } from '../../components/ApiLoadState';
import { useApiResource } from '../../hooks/useApiResource';
import { procurementService, SpendingBreakdown } from '../../services/procurementService';
import { colors, fontSize, radius, spacing } from '../../theme';
import {
  addDays,
  bucketLabel,
  DateRange,
  formatChange,
  formatCurrency,
  formatIsoDate,
  GroupBy,
  parseIsoDate,
  startOfDay,
  toIsoDate,
  validateRange,
} from '../../utils/procurementAnalytics';

type Period = '7d' | '30d' | '3m' | '6m' | '12m' | 'custom';

/** `days` is the preset length; `groupBy` is the sensible default grouping for it. */
const PERIODS: { value: Period; label: string; days: number; groupBy: GroupBy }[] = [
  { value: '7d', label: 'Last 7 days', days: 7, groupBy: 'day' },
  { value: '30d', label: 'Last 30 days', days: 30, groupBy: 'day' },
  { value: '3m', label: 'Last 3 months', days: 91, groupBy: 'week' },
  { value: '6m', label: 'Last 6 months', days: 182, groupBy: 'month' },
  { value: '12m', label: 'Last 12 months', days: 365, groupBy: 'month' },
];

const PERIOD_OPTIONS = [
  ...PERIODS.map(p => ({ label: p.label, value: p.value })),
  { label: 'Custom range', value: 'custom' },
];

const GROUPS: { key: GroupBy; title: string; chartTitle: string }[] = [
  { key: 'day', title: 'Day', chartTitle: 'Daily spend' },
  { key: 'week', title: 'Week', chartTitle: 'Weekly spend' },
  { key: 'month', title: 'Month', chartTitle: 'Monthly spend' },
];

const DEFAULT_PERIOD = PERIODS[3]; // Last 6 months, as in the design

function presetRange(days: number, today: Date): DateRange {
  const end = startOfDay(today);
  return { start: addDays(end, -(days - 1)), end };
}

/**
 * Procurement spending analysis.
 *
 * Lets a manager pick a period, see total procurement spend vs. the previous
 * equivalent period, chart it by day / week / month, and break it down by
 * supplier and inventory category. Data comes from
 * `GET /api/v1/analysis/procurement` (stock received × unit cost).
 */
export function ProcurementSpendingScreen() {
  const today = useMemo(() => startOfDay(new Date()), []);

  const [period, setPeriod] = useState<Period>(DEFAULT_PERIOD.value);
  const [range, setRange] = useState<DateRange>(() => presetRange(DEFAULT_PERIOD.days, today));
  const [groupBy, setGroupBy] = useState<GroupBy>(DEFAULT_PERIOD.groupBy);

  const [startText, setStartText] = useState(toIsoDate(range.start));
  const [endText, setEndText] = useState(toIsoDate(range.end));
  const [rangeError, setRangeError] = useState('');

  const start = toIsoDate(range.start);
  const end = toIsoDate(range.end);
  const load = useCallback(
    (signal: AbortSignal) => procurementService.spending({ start, end, groupBy }, signal),
    [start, end, groupBy],
  );
  const resource = useApiResource(load);
  const report = resource.data;

  const choosePeriod = (value: string) => {
    setPeriod(value as Period);
    setRangeError('');
    const preset = PERIODS.find(p => p.value === value);
    if (!preset) return; // "Custom range" just reveals the date inputs
    const next = presetRange(preset.days, today);
    setRange(next);
    setGroupBy(preset.groupBy);
    setStartText(toIsoDate(next.start));
    setEndText(toIsoDate(next.end));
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

  const chartData = useMemo(
    () =>
      (report?.series ?? []).map(b => ({
        key: b.periodStart,
        label: bucketLabel(b.periodStart, groupBy),
        value: b.total,
      })),
    [report, groupBy],
  );

  const group = GROUPS.find(g => g.key === groupBy)!;

  return (
    <Screen title="Spending">
      <SelectField
        label="Period"
        value={period}
        options={PERIOD_OPTIONS}
        onChange={choosePeriod}
      />

      {period === 'custom' ? (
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

      <ApiLoadState {...resource} />

      {report && !resource.loading ? (
        <>
          {/* Total for the period, compared with the previous equivalent period */}
          <View style={styles.summary} accessible accessibilityLabel="Total procurement spending">
            <View style={styles.flex}>
              <Text style={styles.label}>Total spend</Text>
              <Text style={styles.total}>{formatCurrency(report.total)}</Text>
              <Text style={styles.muted}>
                {formatIsoDate(report.start)} – {formatIsoDate(report.end)} · {report.purchaseCount}{' '}
                {report.purchaseCount === 1 ? 'purchase' : 'purchases'}
              </Text>
              <Text style={styles.muted}>
                Previous period: {formatCurrency(report.previousTotal)}
              </Text>
            </View>
            <ChangeText change={report.changePercent} />
          </View>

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

          <ChartCard
            title={group.chartTitle}
            footer={`Average ${formatCurrency(
              report.total / Math.max(1, report.series.length),
            )} per ${groupBy}`}
          >
            <BarChart
              data={chartData}
              formatValue={formatCurrency}
              emptyText="No purchases in this period."
            />
          </ChartCard>

          <Text style={styles.sectionTitle}>Suppliers</Text>
          <AmountRows rows={report.suppliers} />

          <Text style={styles.sectionTitle}>Categories</Text>
          <AmountRows rows={report.categories} />

          <Text style={styles.footnote}>
            Spending is stock received × unit cost. % change compares with{' '}
            {formatIsoDate(report.previousStart)} – {formatIsoDate(report.previousEnd)}.
          </Text>
        </>
      ) : null}
    </Screen>
  );
}

/** "▲ +12.0%" in orange (spend went up) or "▼ -4.1%" in teal (spend went down). */
function ChangeText({ change }: { change: number | null }) {
  const up = change !== null && change > 0;
  const down = change !== null && change < 0;
  return (
    <Text
      style={[styles.change, up && styles.up, down && styles.down]}
      accessibilityLabel={`Change vs previous period ${formatChange(change)}`}
    >
      {up ? '▲ ' : down ? '▼ ' : ''}
      {formatChange(change)}
    </Text>
  );
}

/** Grey name / amount rows, matching the supplier rows in the design. */
function AmountRows({ rows }: { rows: SpendingBreakdown[] }) {
  if (rows.length === 0) {
    return <Text style={styles.empty}>No purchases in this period.</Text>;
  }
  return (
    <View>
      {rows.map(row => (
        <View
          key={row.name}
          style={styles.row}
          accessible
          accessibilityLabel={`${row.name}: ${formatCurrency(row.total)}, ${formatChange(row.changePercent)}`}
        >
          <Text style={styles.rowName} numberOfLines={1}>
            {row.name}
          </Text>
          <View style={styles.rowRight}>
            <Text style={styles.rowValue}>{formatCurrency(row.total)}</Text>
            <ChangeText change={row.changePercent} />
          </View>
        </View>
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  flex: { flex: 1 },
  custom: { marginBottom: spacing.md },
  dateRow: { flexDirection: 'row', gap: spacing.md },
  summary: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    gap: spacing.md,
    padding: spacing.lg,
    borderRadius: radius,
    backgroundColor: colors.inputBackground,
    marginBottom: spacing.lg,
  },
  label: { fontSize: fontSize.small, color: colors.muted },
  total: { fontSize: 24, fontWeight: '700', color: colors.text, marginVertical: 2 },
  muted: { fontSize: fontSize.small, color: colors.muted, marginTop: 2 },
  chips: { flexDirection: 'row', gap: spacing.sm, marginBottom: spacing.md },
  sectionTitle: {
    fontSize: fontSize.small,
    color: colors.muted,
    marginBottom: spacing.sm,
  },
  row: {
    minHeight: 52,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: spacing.md,
    paddingHorizontal: 14,
    paddingVertical: spacing.sm,
    borderRadius: radius,
    backgroundColor: colors.inputBackground,
    marginBottom: 10,
  },
  rowName: { flex: 1, fontSize: fontSize.body, fontWeight: '500', color: colors.text },
  rowRight: { alignItems: 'flex-end' },
  rowValue: { fontSize: fontSize.body, fontWeight: '600', color: colors.text },
  change: { fontSize: 11, fontWeight: '600', color: colors.muted },
  up: { color: colors.warning },
  down: { color: colors.primary },
  empty: { color: colors.muted, textAlign: 'center', marginVertical: spacing.lg },
  footnote: {
    fontSize: fontSize.small,
    color: colors.muted,
    marginTop: spacing.md,
    marginBottom: spacing.lg,
  },
});
