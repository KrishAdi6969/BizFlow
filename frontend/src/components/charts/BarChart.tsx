import { ScrollView, StyleSheet, Text, View } from 'react-native';
import { colors, spacing } from '../../theme';
import { ChartProps } from './types';

type Props = ChartProps & {
  /** Bar fill colour. @default colors.primary */
  color?: string;
  /** Max number of x-axis labels; extra labels are skipped to avoid crowding. @default 6 */
  maxLabels?: number;
};

const BAR_SLOT = 28;

/**
 * Vertical bar chart built from plain Views (no chart library needed).
 * Bars fill the card width when they fit, and scroll sideways when there are many.
 *
 * Example usage:
 * ```tsx
 * <BarChart
 *   data={[{ label: 'Jun', value: 1240 }, { label: 'Jul', value: 860 }]}
 *   formatValue={formatCurrency}
 * />
 * ```
 */
export function BarChart({
  data,
  height = 140,
  formatValue = String,
  emptyText = 'No data for this period.',
  color = colors.primary,
  maxLabels = 6,
}: Props) {
  if (data.length === 0) {
    return (
      <View style={[styles.empty, { height }]}>
        <Text style={styles.emptyText}>{emptyText}</Text>
      </View>
    );
  }

  const max = Math.max(...data.map(d => d.value), 0) || 1;
  const labelEvery = Math.max(1, Math.ceil(data.length / maxLabels));

  return (
    <ScrollView
      horizontal
      showsHorizontalScrollIndicator={false}
      contentContainerStyle={styles.scroll}
    >
      {data.map((d, i) => (
        <View
          key={d.key ?? d.label}
          style={styles.slot}
          accessible
          accessibilityLabel={`${d.label}: ${formatValue(d.value)}`}
        >
          <View style={[styles.track, { height }]}>
            <View
              style={[
                styles.bar,
                {
                  height: Math.max(2, (Math.max(0, d.value) / max) * height),
                  backgroundColor: color,
                },
              ]}
            />
          </View>
          <Text style={styles.label} numberOfLines={1}>
            {i % labelEvery === 0 ? d.label : ' '}
          </Text>
        </View>
      ))}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  scroll: { flexGrow: 1, justifyContent: 'space-between', gap: spacing.xs },
  slot: { minWidth: BAR_SLOT, flexGrow: 1, alignItems: 'center' },
  track: { width: '100%', justifyContent: 'flex-end', alignItems: 'center' },
  bar: { width: '60%', maxWidth: 28, minWidth: 10, borderRadius: 3 },
  label: { fontSize: 10, color: colors.muted, marginTop: spacing.xs, width: 56, textAlign: 'center' },
  empty: { alignItems: 'center', justifyContent: 'center' },
  emptyText: { fontSize: 12, color: colors.muted },
});
