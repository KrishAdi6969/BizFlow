import { useState } from 'react';
import { LayoutChangeEvent, StyleSheet, Text, View } from 'react-native';
import Svg, { Circle, Line, Polyline } from 'react-native-svg';
import { colors, spacing } from '../../theme';
import { ChartProps } from './types';

type Props = ChartProps & {
  /** Line colour. @default colors.primary */
  color?: string;
  /** Max number of x-axis labels; extra labels are skipped to avoid crowding. @default 6 */
  maxLabels?: number;
};

/** Keeps the end dots and the stroke inside the drawing area. */
const PAD = 6;
/** Above this many points the dots are dropped and only the line is drawn. */
const MAX_DOTS = 31;

const round = (n: number) => Math.round(n * 10) / 10;

/**
 * Line chart drawn with react-native-svg, for values over time.
 * Takes the same `ChartProps` as `BarChart`, so screens can swap between them.
 *
 * Example usage:
 * ```tsx
 * <LineChart
 *   data={[{ label: 'Nov 1', value: 4 }, { label: 'Nov 2', value: 6 }]}
 *   formatValue={v => `${v} kg`}
 * />
 * ```
 */
export function LineChart({
  data,
  height = 140,
  formatValue = String,
  emptyText = 'No data for this period.',
  color = colors.primary,
  maxLabels = 6,
}: Props) {
  const [width, setWidth] = useState(0);

  if (data.length === 0) {
    return (
      <View style={[styles.empty, { height }]}>
        <Text style={styles.emptyText}>{emptyText}</Text>
      </View>
    );
  }

  const max = Math.max(...data.map(d => d.value), 0) || 1;
  const innerWidth = Math.max(0, width - PAD * 2);
  const svgHeight = height + PAD * 2;
  const coords = data.map((d, i) => ({
    x: round(PAD + (data.length === 1 ? innerWidth / 2 : (i * innerWidth) / (data.length - 1))),
    y: round(PAD + (1 - Math.max(0, d.value) / max) * height),
  }));
  const labelEvery = Math.max(1, Math.ceil(data.length / maxLabels));

  return (
    <View
      accessible
      accessibilityLabel={`Line chart. ${data
        .map(d => `${d.label}: ${formatValue(d.value)}`)
        .join(', ')}`}
    >
      <View style={styles.plotRow}>
        <View style={[styles.yAxis, { height: svgHeight }]}>
          <Text style={styles.axisText} numberOfLines={1}>
            {formatValue(max)}
          </Text>
          <Text style={styles.axisText}>0</Text>
        </View>
        <View style={styles.plot} onLayout={(e: LayoutChangeEvent) => setWidth(e.nativeEvent.layout.width)}>
          {width > 0 ? (
            <Svg width={width} height={svgHeight}>
              <Line
                x1={PAD}
                y1={PAD + height}
                x2={width - PAD}
                y2={PAD + height}
                stroke={colors.border}
                strokeWidth={1}
              />
              <Polyline
                points={coords.map(c => `${c.x},${c.y}`).join(' ')}
                fill="none"
                stroke={color}
                strokeWidth={2}
                strokeLinejoin="round"
                strokeLinecap="round"
              />
              {data.length <= MAX_DOTS
                ? coords.map((c, i) => (
                    <Circle key={data[i].key ?? data[i].label} cx={c.x} cy={c.y} r={3} fill={color} />
                  ))
                : null}
            </Svg>
          ) : (
            <View style={{ height: svgHeight }} />
          )}
        </View>
      </View>
      <View style={styles.xAxis}>
        {data.map((d, i) => (
          <Text key={d.key ?? d.label} style={styles.label} numberOfLines={1}>
            {i % labelEvery === 0 ? d.label : ' '}
          </Text>
        ))}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  plotRow: { flexDirection: 'row' },
  yAxis: {
    justifyContent: 'space-between',
    alignItems: 'flex-end',
    paddingRight: spacing.xs,
    maxWidth: 64,
  },
  axisText: { fontSize: 10, color: colors.muted },
  plot: { flex: 1 },
  xAxis: { flexDirection: 'row', marginTop: spacing.xs, marginLeft: 24 },
  label: { flex: 1, fontSize: 10, color: colors.muted, textAlign: 'left' },
  empty: { alignItems: 'center', justifyContent: 'center' },
  emptyText: { fontSize: 12, color: colors.muted },
});
