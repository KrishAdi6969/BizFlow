import { ReactNode } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { colors, fontSize, radius, spacing } from '../../theme';

type Props = {
  /** Optional heading inside the card, e.g. "Monthly spend". */
  title?: string;
  /** Optional muted line under the chart, e.g. totals or averages. */
  footer?: string;
  /** The chart itself (`BarChart`, or any future chart type). */
  children: ReactNode;
};

/**
 * Standard container for charts so every analytics screen looks the same,
 * whichever chart type goes inside.
 *
 * Example usage:
 * ```tsx
 * <ChartCard title="Monthly spend" footer="Average $1,240 per month">
 *   <BarChart data={data} formatValue={formatCurrency} />
 * </ChartCard>
 * ```
 */
export function ChartCard({ title, footer, children }: Props) {
  return (
    <View style={styles.card}>
      {title ? <Text style={styles.title}>{title}</Text> : null}
      {children}
      {footer ? <Text style={styles.footer}>{footer}</Text> : null}
    </View>
  );
}

const styles = StyleSheet.create({
  card: {
    backgroundColor: colors.inputBackground,
    borderRadius: radius,
    borderWidth: 1,
    borderColor: colors.border,
    padding: spacing.lg,
    marginBottom: spacing.lg,
  },
  title: {
    fontSize: fontSize.small,
    fontWeight: '500',
    color: colors.muted,
    marginBottom: spacing.md,
  },
  footer: { fontSize: fontSize.small, color: colors.muted, marginTop: spacing.sm },
});
