import { useCallback, useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import {
  Banner,
  Button,
  ChartCard,
  FilterChip,
  Screen,
  SearchOption,
  SearchSelectField,
  TextField,
} from '../../components';
import { ApiLoadState } from '../../components/ApiLoadState';
import { useApiResource } from '../../hooks/useApiResource';
import { analysisService } from '../../services/analysisService';
import { colors, fontSize, spacing } from '../../theme';
import {
  presetRange,
  validateConsumptionRange,
} from '../../utils/consumptionFormat';
import {
  DateRange,
  parseIsoDate,
  startOfDay,
  toIsoDate,
} from '../../utils/procurementAnalytics';
import { SupplierPriceChart } from './SupplierPriceChart';

function monthsIn(range: DateRange) {
  const { start, end } = range;
  const months: { key: string; label: string }[] = [];
  for (
    let month = new Date(start.getFullYear(), start.getMonth(), 1);
    month <= end;
    month = new Date(month.getFullYear(), month.getMonth() + 1, 1)
  ) {
    months.push({
      key: toIsoDate(month),
      label: month.toLocaleDateString('en', {
        month: 'short',
        year: 'numeric',
      }),
    });
  }
  return months;
}

const formatPrice = (price: number) => price.toFixed(2);
const supplierColors = [
  colors.primary,
  '#1d4ed8',
  '#b45309',
  '#9333ea',
  '#be123c',
];

export function SupplierComparisonScreen() {
  const [item, setItem] = useState<SearchOption>();
  const [today] = useState(() => startOfDay(new Date()));
  const [range, setRange] = useState(() => presetRange('3m', today)!);
  const [startText, setStartText] = useState(() => toIsoDate(range.start));
  const [endText, setEndText] = useState(() => toIsoDate(range.end));
  const [rangeError, setRangeError] = useState('');
  const [grouping, setGrouping] = useState<'monthly' | 'daily'>('monthly');
  const itemId = item ? Number(item.value) : undefined;
  const start = toIsoDate(range.start);
  const end = toIsoDate(range.end);

  const loadItems = useCallback(
    async (q: string, page: number, signal: AbortSignal) => {
      const result = await analysisService.searchItems(q, page, 20, signal);
      return {
        options: result.items.map(option => ({
          label: option.sku
            ? `${option.name} (${option.sku} ${option.unit})`
            : option.name,
          value: String(option.itemId),
        })),
        hasMore: result.hasMore,
      };
    },
    [],
  );
  const loadComparison = useCallback(
    (signal: AbortSignal) =>
      analysisService.compareSuppliers(
        { itemId: Number(itemId), start, end },
        signal,
      ),
    [itemId, start, end],
  );
  const resource = useApiResource(itemId === undefined ? null : loadComparison);
  const report = resource.data;
  const periods =
    grouping === 'monthly'
      ? monthsIn(range)
      : [
          ...new Set(
            report?.suppliers.flatMap(supplier =>
              supplier.dailyPriceTrend.map(point => point.date),
            ),
          ),
        ]
          .sort()
          .map(date => ({ key: date, label: date }));
  const series =
    report?.suppliers
      .map((supplier, index) => {
        const prices = new Map(
          grouping === 'monthly'
            ? supplier.priceTrend.map(point => [
                point.monthStart,
                point.weightedUnitCost,
              ])
            : supplier.dailyPriceTrend.map(point => [
                point.date,
                point.weightedUnitCost,
              ]),
        );
        return {
          name: supplier.name,
          color: supplierColors[index % supplierColors.length],
          prices,
        };
      })
      .filter(supplier => supplier.prices.size > 0) ?? [];

  const applyRange = () => {
    const error = validateConsumptionRange(startText, endText, today);
    setRangeError(error ?? '');
    if (!error) {
      setRange({
        start: parseIsoDate(startText)!,
        end: parseIsoDate(endText)!,
      });
    }
  };

  return (
    <Screen title="Suppliers">
      <SearchSelectField
        label="Item"
        valueLabel={item?.label ?? 'Select an item'}
        loadPage={loadItems}
        onChange={setItem}
        placeholder="Search items"
        emptyText="No items match."
      />
      <View style={styles.dateRow}>
        <View style={styles.date}>
          <TextField
            label="Start date"
            placeholder="YYYY-MM-DD"
            value={startText}
            onChangeText={setStartText}
          />
        </View>
        <View style={styles.date}>
          <TextField
            label="End date"
            placeholder="YYYY-MM-DD"
            value={endText}
            onChangeText={setEndText}
          />
        </View>
      </View>
      {rangeError ? <Banner message={rangeError} variant="error" /> : null}
      <Button title="Apply range" variant="outline" onPress={applyRange} />
      {itemId === undefined ? (
        <Text style={styles.caption}>
          Select an item to compare supplier prices.
        </Text>
      ) : (
        <ApiLoadState
          {...resource}
          empty={report?.suppliers.length === 0}
          emptyMessage="No supplier receipts were found for this item and date range."
        />
      )}
      {!!report?.suppliers.length && (
        <>
          <View style={[styles.row, styles.header]}>
            <Text style={[styles.heading, styles.name]}>Supplier</Text>
            <Text style={[styles.heading, styles.metric]}>
              Price / {report.unit}
            </Text>
            <Text style={[styles.heading, styles.received]}>Last received</Text>
            <Text style={[styles.heading, styles.metric]}>Qty received</Text>
          </View>
          {report.suppliers.map(supplier => (
            <View key={supplier.name} style={styles.row}>
              <Text style={[styles.value, styles.name]}>{supplier.name}</Text>
              <Text style={[styles.value, styles.metric]}>
                {supplier.latestUnitCost === null
                  ? '—'
                  : formatPrice(supplier.latestUnitCost)}
              </Text>
              <Text style={[styles.value, styles.received]}>
                {supplier.latestReceiptDate}
              </Text>
              <Text style={[styles.value, styles.metric]}>
                {supplier.quantityReceived.toLocaleString('en', {
                  maximumFractionDigits: 3,
                })}
              </Text>
            </View>
          ))}
          <Text style={styles.section}>Price / {report.unit}</Text>
          <View style={styles.chartFilters}>
            <FilterChip
              title="Monthly"
              selected={grouping === 'monthly'}
              onPress={() => setGrouping('monthly')}
            />
            <FilterChip
              title="Daily"
              selected={grouping === 'daily'}
              onPress={() => setGrouping('daily')}
            />
          </View>
          <ChartCard>
            <SupplierPriceChart periods={periods} suppliers={series} />
          </ChartCard>
        </>
      )}
    </Screen>
  );
}

const styles = StyleSheet.create({
  dateRow: { flexDirection: 'row', gap: spacing.sm },
  date: { flex: 1 },
  chartFilters: {
    flexDirection: 'row',
    gap: spacing.sm,
    marginVertical: spacing.sm,
  },
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingVertical: spacing.sm,
  },
  header: {
    marginTop: spacing.md,
    borderBottomWidth: 1,
    borderBottomColor: colors.border,
  },
  heading: { color: colors.muted, fontSize: fontSize.small, fontWeight: '600' },
  value: { color: colors.text, fontSize: fontSize.small },
  name: { flex: 1.35, paddingRight: spacing.xs },
  metric: { flex: 1, textAlign: 'right' },
  received: { flex: 1.45, textAlign: 'right' },
  caption: {
    color: colors.muted,
    fontSize: fontSize.small,
    marginTop: spacing.md,
  },
  section: {
    color: colors.text,
    fontSize: fontSize.title,
    fontWeight: '600',
    marginTop: spacing.lg,
  },
});
