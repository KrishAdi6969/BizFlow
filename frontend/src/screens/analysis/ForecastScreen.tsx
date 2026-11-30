import { useCallback, useEffect, useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import AsyncStorage from '@react-native-async-storage/async-storage';
import { ChartCard, LineChart, Screen, SelectField } from '../../components';
import { ApiLoadState } from '../../components/ApiLoadState';
import { useApiResource } from '../../hooks/useApiResource';
import { forecastService, ItemForecast } from '../../services/forecastService';
import { colors, fontSize, radius, spacing } from '../../theme';
import { formatQuantity } from '../../utils/consumptionFormat';
import {
  addDays,
  formatDate,
  formatIsoDate,
  parseIsoDate,
} from '../../utils/procurementAnalytics';

/** The warning period is remembered on this device between visits. */
export const HORIZON_STORAGE_KEY = '@bizflow_forecast_horizon_days';
const DEFAULT_HORIZON = 14;

const HORIZON_OPTIONS = [
  { label: 'Next 7 days', value: '7' },
  { label: 'Next 14 days', value: '14' },
  { label: 'Next 30 days', value: '30' },
  { label: 'Next 60 days', value: '60' },
];

/** Most points drawn on the projection, so long warning periods stay readable. */
const MAX_POINTS = 15;

/** "~3 days", "~1 day", "today" */
function formatDaysLeft(days: number): string {
  const whole = Math.floor(days);
  if (whole <= 0) return 'today';
  return `~${whole} ${whole === 1 ? 'day' : 'days'}`;
}

/** Projected stock from today until the end of the warning period, never below zero. */
function projection(item: ItemForecast, asOf: string, horizonDays: number) {
  const start = parseIsoDate(asOf);
  if (!start) return [];
  const rate = item.dailyUsage ?? 0;
  const step = Math.max(1, Math.ceil(horizonDays / (MAX_POINTS - 1)));
  const points = [];
  for (let day = 0; day <= horizonDays; day += step) {
    const label = formatDate(addDays(start, day)).split(',')[0];
    points.push({ key: String(day), label, value: Math.max(0, item.onHand - rate * day) });
  }
  return points;
}

/** The muted line under an item: when it runs out and why, or why it can't be estimated. */
function detail(item: ItemForecast): string {
  const left = `${formatQuantity(item.onHand, item.unit)} left`;
  switch (item.status) {
    case 'OUT_OF_STOCK':
      return 'No stock on hand';
    case 'INSUFFICIENT_DATA':
      return `${left} · needs at least 7 days of history and 3 removals`;
    case 'NOT_USED':
      return `${left} · none used in the last ${item.historyDays} days`;
    default:
      return `Est. ${formatIsoDate(item.depletionDate ?? '')} · ${left} · uses ${formatQuantity(
        item.dailyUsage ?? 0,
        item.unit,
      )}/day`;
  }
}

/**
 * Inventory forecast (Story #41).
 *
 * Estimates when each item runs out from its stock on hand and its average daily usage over the last
 * 90 days. Items expected to run out within the chosen warning period are highlighted with a suggested
 * reorder quantity; items with too little history are marked as having insufficient data. The forecast
 * is recalculated by the backend on every visit, so new receipts and removals show up straight away.
 */
export function ForecastScreen() {
  const [horizon, setHorizon] = useState<number | null>(null);
  const [selectedId, setSelectedId] = useState<number | null>(null);

  useEffect(() => {
    AsyncStorage.getItem(HORIZON_STORAGE_KEY)
      .then(saved => setHorizon(saved && Number(saved) > 0 ? Number(saved) : DEFAULT_HORIZON))
      .catch(() => setHorizon(DEFAULT_HORIZON));
  }, []);

  const chooseHorizon = (value: string) => {
    setHorizon(Number(value));
    AsyncStorage.setItem(HORIZON_STORAGE_KEY, value).catch(() => {});
  };

  const loader = useCallback(
    (signal: AbortSignal) => forecastService.forecast(horizon!, signal),
    [horizon],
  );
  const { data, error, loading, retry } = useApiResource(horizon === null ? null : loader);

  const atRisk = data?.items.filter(i => i.atRisk) ?? [];
  const others = data?.items.filter(i => !i.atRisk) ?? [];
  const chartable = data?.items.filter(i => i.dailyUsage !== null || i.status === 'OUT_OF_STOCK') ?? [];
  const selected =
    chartable.find(i => i.itemId === selectedId) ?? chartable.find(i => i.atRisk) ?? chartable[0];
  const reorders = atRisk.filter(i => i.suggestedReorder !== null);

  return (
    <Screen title="Forecast">
      {horizon !== null ? (
        <SelectField
          label="Highlight items running out within"
          value={String(horizon)}
          options={HORIZON_OPTIONS}
          onChange={chooseHorizon}
        />
      ) : null}

      <ApiLoadState
        loading={loading}
        error={error}
        retry={retry}
        empty={!!data && data.items.length === 0}
        emptyMessage="Add inventory items to see a forecast."
      />

      {data && !error && data.items.length > 0 ? (
        <>
          {selected ? (
            <ChartCard
              title={`Projected stock · ${selected.name} (${selected.unit})`}
              footer={
                selected.depletionDate
                  ? `Runs out around ${formatIsoDate(selected.depletionDate)}`
                  : 'Not expected to run out in this period'
              }
            >
              <LineChart
                data={projection(selected, data.asOf, data.horizonDays)}
                formatValue={v => formatQuantity(v, selected.unit)}
                color={selected.atRisk ? colors.warning : colors.primary}
              />
            </ChartCard>
          ) : null}

          <Text style={styles.muted}>
            {`Based on usage over the last ${data.lookbackDays} days. Tap an item to chart it.`}
          </Text>

          {atRisk.length === 0 ? (
            <Text style={styles.muted}>
              {`Nothing is expected to run out in the next ${data.horizonDays} days.`}
            </Text>
          ) : (
            atRisk.map(item => (
              <ItemRow
                key={item.itemId}
                item={item}
                selected={item.itemId === selected?.itemId}
                onPress={() => setSelectedId(item.itemId)}
              />
            ))
          )}

          {reorders.map(item => (
            <View key={item.itemId} style={styles.reorder}>
              <Text style={styles.reorderText}>
                {`Suggested reorder: ${formatQuantity(item.suggestedReorder!, item.unit)} ${item.name.toLowerCase()}`}
              </Text>
            </View>
          ))}

          {others.length > 0 ? (
            <>
              <Text accessibilityRole="header" style={styles.heading}>
                Other items
              </Text>
              {others.map(item => (
                <ItemRow
                  key={item.itemId}
                  item={item}
                  selected={item.itemId === selected?.itemId}
                  onPress={() => setSelectedId(item.itemId)}
                />
              ))}
            </>
          ) : null}
        </>
      ) : null}
    </Screen>
  );
}

function ItemRow({
  item,
  selected,
  onPress,
}: {
  item: ItemForecast;
  selected: boolean;
  onPress: () => void;
}) {
  let title = item.name;
  let value = '';
  switch (item.status) {
    case 'OUT_OF_STOCK':
      title = `${item.name} is out of stock`;
      value = 'now';
      break;
    case 'RUNS_OUT_SOON':
      title = `${item.name} runs out`;
      value = formatDaysLeft(item.daysLeft ?? 0);
      break;
    case 'OK':
      value = formatDaysLeft(item.daysLeft ?? 0);
      break;
    case 'NOT_USED':
      value = 'Not used recently';
      break;
    case 'INSUFFICIENT_DATA':
      value = 'Insufficient data';
      break;
  }
  const disabled = item.status === 'INSUFFICIENT_DATA' || item.status === 'NOT_USED';

  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={`${title}, ${value}`}
      accessibilityState={{ selected, disabled }}
      disabled={disabled}
      onPress={onPress}
      testID={`forecast-${item.itemId}`}
      style={[
        styles.row,
        item.atRisk ? styles.rowAtRisk : styles.rowNeutral,
        selected && styles.rowSelected,
      ]}
    >
      <View style={styles.rowTop}>
        <Text style={[styles.rowTitle, item.atRisk && styles.atRiskText]}>{title}</Text>
        <Text
          style={[
            styles.rowValue,
            item.atRisk ? styles.atRiskText : null,
            disabled ? styles.mutedValue : null,
          ]}
        >
          {value}
        </Text>
      </View>
      <Text style={styles.rowDetail}>{detail(item)}</Text>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  muted: { color: colors.muted, fontSize: fontSize.small, marginBottom: spacing.md },
  heading: {
    fontSize: fontSize.button,
    fontWeight: '600',
    color: colors.text,
    marginTop: spacing.lg,
    marginBottom: spacing.md,
  },
  row: {
    borderRadius: radius,
    padding: spacing.md,
    marginBottom: spacing.sm,
    borderWidth: 1,
    borderColor: 'transparent',
  },
  rowAtRisk: { backgroundColor: colors.warningLight },
  rowNeutral: { backgroundColor: colors.inputBackground },
  rowSelected: { borderColor: colors.primary },
  rowTop: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
  rowTitle: { flex: 1, color: colors.text, fontSize: fontSize.body, fontWeight: '500' },
  rowValue: { color: colors.text, fontSize: fontSize.body, fontWeight: '500' },
  atRiskText: { color: colors.warning },
  mutedValue: { color: colors.muted, fontWeight: '400' },
  rowDetail: { color: colors.muted, fontSize: fontSize.small, marginTop: spacing.xs },
  reorder: {
    backgroundColor: colors.primaryLight,
    borderRadius: radius,
    padding: spacing.md,
    marginBottom: spacing.sm,
  },
  reorderText: { color: colors.primary, fontSize: fontSize.body },
});
