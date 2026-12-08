import { StyleSheet, Text, View } from 'react-native';
import { Banner, Button, SelectField, TextField } from '../../components';
import { analysisService } from '../../services/analysisService';
import { colors, spacing } from '../../theme';

/**
 * Shared SearchSelectField page loader for analysis item pickers.
 * Formats item labels consistently as "Name (SKU unit)" when SKU is present.
 */
export async function loadAnalysisItemPage(
  q: string,
  page: number,
  signal: AbortSignal,
) {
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
}

type PeriodRangePickerProps = {
  period: string;
  options: { label: string; value: string }[];
  onChangePeriod: (value: string) => void;
  startText: string;
  endText: string;
  onChangeStart: (value: string) => void;
  onChangeEnd: (value: string) => void;
  rangeError?: string;
  onApplyRange: () => void;
};

/**
 * Shared period dropdown + custom start/end date range controls used across
 * Analysis screens (Procurement Spending, Stock Consumption).
 */
export function PeriodRangePicker({
  period,
  options,
  onChangePeriod,
  startText,
  endText,
  onChangeStart,
  onChangeEnd,
  rangeError,
  onApplyRange,
}: PeriodRangePickerProps) {
  return (
    <>
      <SelectField
        label="Period"
        value={period}
        options={options}
        onChange={onChangePeriod}
      />
      {period === 'custom' ? (
        <View style={styles.custom}>
          <View style={styles.dateRow}>
            <View style={styles.flex}>
              <TextField
                label="Start date"
                placeholder="YYYY-MM-DD"
                value={startText}
                onChangeText={onChangeStart}
                keyboardType="numbers-and-punctuation"
              />
            </View>
            <View style={styles.flex}>
              <TextField
                label="End date"
                placeholder="YYYY-MM-DD"
                value={endText}
                onChangeText={onChangeEnd}
                keyboardType="numbers-and-punctuation"
              />
            </View>
          </View>
          {rangeError ? <Banner message={rangeError} variant="error" /> : null}
          <Button title="Apply range" onPress={onApplyRange} />
        </View>
      ) : null}
    </>
  );
}

/**
 * Renders a directional percentage change badge ("▲ +12.0%" in warning orange
 * or "▼ -4.1%" in primary teal) for period-over-period comparisons.
 */
export function ChangeText({
  change,
  formatChange,
}: {
  change: number | null;
  formatChange: (value: number | null) => string;
}) {
  const up = change !== null && change > 0;
  const down = change !== null && change < 0;
  const formatted = formatChange(change);

  return (
    <Text
      style={[styles.change, up && styles.up, down && styles.down]}
      accessibilityLabel={`Change vs previous period ${formatted}`}
    >
      {up ? '▲ ' : down ? '▼ ' : ''}
      {formatted}
    </Text>
  );
}

const styles = StyleSheet.create({
  flex: { flex: 1 },
  custom: { marginBottom: spacing.md },
  dateRow: { flexDirection: 'row', gap: spacing.md },
  change: { fontSize: 11, fontWeight: '600', color: colors.muted },
  up: { color: colors.warning },
  down: { color: colors.primary },
});
