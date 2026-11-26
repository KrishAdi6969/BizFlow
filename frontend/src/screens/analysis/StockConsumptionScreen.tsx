import { useCallback, useEffect, useMemo, useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import {
  Banner,
  BarChart,
  Button,
  ChartCard,
  FilterChip,
  LineChart,
  Screen,
  SelectField,
  TextField,
} from '../../components';
import { ApiLoadState } from '../../components/ApiLoadState';
import { useAuth } from '../../context/AuthContext';
import { useApiResource } from '../../hooks/useApiResource';
import {
  analysisService,
  ConsumptionGrouping,
  ConsumptionQuery,
  ItemConsumption,
} from '../../services/analysisService';
import { fetchItems } from '../../services/inventoryService';
import { colors, fontSize, radius, spacing } from '../../theme';
import {
  bucketLabel,
  ConsumptionPeriod,
  defaultGrouping,
  formatQuantity,
  formatRate,
  presetRange,
  topByValue,
  validateConsumptionRange,
} from '../../utils/consumptionFormat';
import {
  DateRange,
  formatChange,
  formatCurrency,
  formatDate,
  parseIsoDate,
  startOfDay,
  toIsoDate,
} from '../../utils/procurementAnalytics';

const ALL_ITEMS = 'all';
const DEFAULT_PERIOD: ConsumptionPeriod = '3m';

const PERIOD_OPTIONS: { label: string; value: ConsumptionPeriod }[] = [
  { label: 'Last 7 days', value: '7d' },
  { label: 'Last 30 days', value: '30d' },
  { label: 'Last 3 months', value: '3m' },
  { label: 'Last 6 months', value: '6m' },
  { label: 'Last 12 months', value: '12m' },
  { label: 'Custom range', value: 'custom' },
];

const GROUPS: { key: ConsumptionGrouping; title: string }[] = [
  { key: 'DAY', title: 'Day' },
  { key: 'WEEK', title: 'Week' },
  { key: 'MONTH', title: 'Month' },
];

type Props = {
  /** Injectable for tests; defaults to the current date. */
  today?: Date;
};

/**
 * Stock consumption analysis (Story #40).
 *
 * Shows how quickly inventory is used, wasted or sold over a period: each item's weekly rate and
 * total, compared with the previous period of the same length, highest consumption first. With
 * one item selected it charts usage over time; with all items it charts the top items by value,
 * since quantities in different units can't share an axis.
 */
export function StockConsumptionScreen({ today: todayProp }: Props) {
  const today = useMemo(() => startOfDay(todayProp ?? new Date()), [todayProp]);
  const { token, businessId } = useAuth();

  const [itemValue, setItemValue] = useState(ALL_ITEMS);
  const [itemOptions, setItemOptions] = useState([{ label: 'All items', value: ALL_ITEMS }]);
  const [period, setPeriod] = useState<ConsumptionPeriod>(DEFAULT_PERIOD);
  const [range, setRange] = useState<DateRange>(() => presetRange(DEFAULT_PERIOD, today)!);
  const [groupBy, setGroupBy] = useState<ConsumptionGrouping>(() => defaultGrouping(range));
  const [startText, setStartText] = useState(toIsoDate(range.start));
  const [endText, setEndText] = useState(toIsoDate(range.end));
  const [rangeError, setRangeError] = useState('');

  // The picker lists every inventory item; if that fails, "All items" still works
  useEffect(() => {
    if (!token || !businessId) return;
    let active = true;
    fetchItems({ token, businessId: Number(businessId) }, { q: '', lowOnly: false, categoryId: null })
      .then(rows => {
        if (!active) return;
        const sorted = [...rows].sort((a, b) => a.name.localeCompare(b.name));
        setItemOptions([
          { label: 'All items', value: ALL_ITEMS },
          ...sorted.map(row => ({ label: row.name, value: String(row.itemId) })),
        ]);
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, [token, businessId]);

  const itemId = itemValue === ALL_ITEMS ? undefined : Number(itemValue);
  const from = toIsoDate(range.start);
  const to = toIsoDate(range.end);
  const query = useMemo<ConsumptionQuery>(
    () => (itemId === undefined ? { from, to, groupBy } : { from, to, itemId, groupBy }),
    [from, to, itemId, groupBy],
  );
  const loader = useCallback(
    (signal: AbortSignal) => analysisService.consumption(query, signal),
    [query],
  );
  const { data, error, loading, retry } = useApiResource(loader);

  const applyRange = (next: DateRange) => {
    setRange(next);
    setGroupBy(defaultGrouping(next));
    setStartText(toIsoDate(next.start));
    setEndText(toIsoDate(next.end));
  };

  const choosePeriod = (value: string) => {
    setPeriod(value as ConsumptionPeriod);
    setRangeError('');
    const preset = presetRange(value as ConsumptionPeriod, today);
    if (preset) applyRange(preset); // "Custom range" just reveals the date inputs
  };

  const applyCustomRange = () => {
    const message = validateConsumptionRange(startText, endText, today);
    if (message) {
      setRangeError(message);
      return;
    }
    setRangeError('');
    applyRange({ start: parseIsoDate(startText)!, end: parseIsoDate(endText)! });
  };

  const selected = itemId === undefined ? undefined : data?.items.find(i => i.itemId === itemId);
  const previousFrom = data ? parseIsoDate(data.previousFrom) : null;
  const previousTo = data ? parseIsoDate(data.previousTo) : null;

  return (
    <Screen title="Consumption">
      <SelectField label="Item" value={itemValue} options={itemOptions} onChange={setItemValue} />
      <SelectField label="Period" value={period} options={PERIOD_OPTIONS} onChange={choosePeriod} />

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

      <ApiLoadState
        loading={loading}
        error={error}
        retry={retry}
        empty={!!data && data.items.length === 0}
        emptyMessage="No stock was used, wasted or sold in this period."
      />

      {data && !error && data.items.length > 0 ? (
        <>
          {previousFrom && previousTo ? (
            <Text style={styles.muted}>
              {`Compared with ${formatDate(previousFrom)} – ${formatDate(previousTo)}`}
            </Text>
          ) : null}

          {itemId !== undefined ? (
            <>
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
                title={selected ? `Usage over time (${selected.unit})` : 'Usage over time'}
                footer={selected ? `Average ${formatRate(selected.perWeek, selected.unit)}` : undefined}
              >
                <LineChart
                  data={data.series.map(p => ({
                    key: p.start,
                    label: bucketLabel(p, data.groupBy),
                    value: p.quantity,
                  }))}
                  formatValue={v => formatQuantity(v, selected?.unit ?? '')}
                  emptyText="No consumption in this period."
                />
              </ChartCard>
            </>
          ) : (
            <ChartCard title="Top items by value consumed" footer="At each item's latest receipt cost">
              <BarChart
                data={topByValue(data.items).map(i => ({
                  key: String(i.itemId),
                  label: i.name,
                  value: i.value!,
                }))}
                formatValue={formatCurrency}
                emptyText="Record unit costs when receiving stock to compare items by value."
              />
            </ChartCard>
          )}

          <Text style={styles.sectionTitle}>Items</Text>
          {data.items.map(item => (
            <ItemRow key={item.itemId} item={item} onPress={() => setItemValue(String(item.itemId))} />
          ))}

          <Text style={styles.footnote}>
            Consumption is stock removed as used, wasted or sold. Items are ranked by value at
            their latest receipt cost, then by quantity.
          </Text>
        </>
      ) : null}
    </Screen>
  );
}

/** "▲ +12.0%" in orange (more consumed) or "▼ -4.1%" in teal (less consumed). */
function ChangeText({ change }: { change: number | null }) {
  const up = change !== null && change > 0;
  const down = change !== null && change < 0;
  return (
    <Text style={[styles.change, up && styles.up, down && styles.down]}>
      {up ? '▲ ' : down ? '▼ ' : ''}
      {formatChange(change)}
    </Text>
  );
}

/** Grey name / rate row, as in the design ("Flour  24 kg/wk"), with total and change underneath. */
function ItemRow({ item, onPress }: { item: ItemConsumption; onPress: () => void }) {
  const rate = formatRate(item.perWeek, item.unit);
  const total = `${formatQuantity(item.total, item.unit)} total`;
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={`${item.name}${item.top ? ', top consumer' : ''}: ${rate}, ${total}, change ${formatChange(item.changePercent)}`}
      onPress={onPress}
      style={styles.row}
    >
      <View style={styles.rowLeft}>
        <View style={styles.nameLine}>
          <Text style={styles.rowName} numberOfLines={1}>
            {item.name}
          </Text>
          {item.top ? <Text style={styles.badge}>Top</Text> : null}
        </View>
        <Text style={styles.rowSub}>{total}</Text>
      </View>
      <View style={styles.rowRight}>
        <Text style={styles.rowValue}>{rate}</Text>
        <ChangeText change={item.changePercent} />
      </View>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  flex: { flex: 1 },
  custom: { marginBottom: spacing.md },
  dateRow: { flexDirection: 'row', gap: spacing.md },
  muted: { fontSize: fontSize.small, color: colors.muted, marginBottom: spacing.md },
  chips: { flexDirection: 'row', gap: spacing.sm, marginBottom: spacing.md },
  sectionTitle: { fontSize: fontSize.small, color: colors.muted, marginBottom: spacing.sm },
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
  rowLeft: { flex: 1 },
  nameLine: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
  rowName: { flexShrink: 1, fontSize: fontSize.body, fontWeight: '500', color: colors.text },
  badge: {
    fontSize: 10,
    fontWeight: '600',
    color: colors.primary,
    backgroundColor: colors.primaryLight,
    paddingHorizontal: 6,
    paddingVertical: 1,
    borderRadius: 8,
    overflow: 'hidden',
  },
  rowSub: { fontSize: fontSize.small, color: colors.muted, marginTop: 2 },
  rowRight: { alignItems: 'flex-end' },
  rowValue: { fontSize: fontSize.body, fontWeight: '600', color: colors.text },
  change: { fontSize: 11, fontWeight: '600', color: colors.muted },
  up: { color: colors.warning },
  down: { color: colors.primary },
  footnote: {
    fontSize: fontSize.small,
    color: colors.muted,
    marginTop: spacing.md,
    marginBottom: spacing.lg,
  },
});
