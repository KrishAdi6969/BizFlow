import { useRef } from 'react';
import { ScrollView, ScrollViewInstance, StyleSheet, Text, View } from 'react-native';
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
  const scrollRef = useRef<ScrollViewInstance>(null);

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
      ref={scrollRef}
      horizontal
      showsHorizontalScrollIndicator={false}
      contentContainerStyle={styles.scroll}
      // Time series read left to right, so open on the latest periods when the bars overflow
      onContentSizeChange={() => scrollRef.current?.scrollToEnd({ animated: false })}
    >
      {data.map((d, i) => {
        // Keep tiny values visible, but draw nothing for zero so empty periods don't look like data
        const barHeight = d.value > 0 ? Math.max(2, (d.value / max) * height) : 0;
        return (
          <View
            key={d.key ?? d.label}
            style={styles.slot}
            accessible
            accessibilityLabel={`${d.label}: ${formatValue(d.value)}`}
          >
            <View style={[styles.track, { height }]}>
              <View style={[styles.bar, { height: barHeight, backgroundColor: color }]} />
            </View>
            <Text style={styles.label} numberOfLines={1}>
              {i % labelEvery === 0 ? d.label : ' '}
            </Text>
          </View>
        );
      })}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  // No gap between slots, so the baseline stays unbroken; the bars are narrower than their slots
  scroll: { flexGrow: 1 },
  slot: { minWidth: BAR_SLOT, flexGrow: 1, alignItems: 'center' },
  // The bottom border joins across slots into one solid baseline
  track: {
    width: '100%',
    justifyContent: 'flex-end',
    alignItems: 'center',
    borderBottomWidth: 1,
    borderBottomColor: colors.border,
  },
  bar: { width: '60%', maxWidth: 28, minWidth: 10, borderRadius: 3 },
  label: { fontSize: 10, color: colors.muted, marginTop: spacing.xs, width: 56, textAlign: 'center' },
  empty: { alignItems: 'center', justifyContent: 'center' },
  emptyText: { fontSize: 12, color: colors.muted },
});
