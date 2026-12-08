import { ScrollView, StyleSheet, Text, View } from 'react-native';
import { colors, spacing } from '../../theme';

type Period = { key: string; label: string };
type Supplier = { name: string; color: string; prices: Map<string, number> };

const HEIGHT = 120;
const formatPrice = (price: number) => price.toFixed(2);

export function SupplierPriceChart({
  periods,
  suppliers,
}: {
  periods: Period[];
  suppliers: Supplier[];
}) {
  const pricedPeriods = periods.filter(period =>
    suppliers.some(supplier => supplier.prices.has(period.key)),
  );
  if (!pricedPeriods.length) {
    return (
      <Text style={styles.empty}>
        No prices were recorded for these receipts.
      </Text>
    );
  }

  const max = suppliers.reduce((highest, supplier) => {
    for (const price of supplier.prices.values()) {
      highest = Math.max(highest, price);
    }
    return highest;
  }, 0);

  return (
    <View>
      <ScrollView horizontal contentContainerStyle={styles.groups}>
        {pricedPeriods.map(period => (
          <View key={period.key} style={styles.group}>
            <View style={styles.bars}>
              {suppliers.map(supplier => {
                const price = supplier.prices.get(period.key);
                const barHeight =
                  price !== undefined && max
                    ? Math.max(2, HEIGHT * (price / max))
                    : 2;
                return (
                  <View key={supplier.name} style={styles.slot}>
                    {price !== undefined && (
                      <View
                        accessible
                        accessibilityLabel={`${period.label}, ${
                          supplier.name
                        }, ${formatPrice(price)}`}
                        style={styles.measure}
                      >
                        <Text style={styles.price}>{formatPrice(price)}</Text>
                        <View
                          style={[
                            styles.bar,
                            {
                              height: barHeight,
                              backgroundColor: supplier.color,
                            },
                          ]}
                        />
                      </View>
                    )}
                  </View>
                );
              })}
            </View>
            <Text style={styles.label}>{period.label}</Text>
          </View>
        ))}
      </ScrollView>
      <View style={styles.legend}>
        {suppliers.map(supplier => (
          <View key={supplier.name} style={styles.legendEntry}>
            <View
              style={[styles.swatch, { backgroundColor: supplier.color }]}
            />
            <Text style={styles.label}>{supplier.name}</Text>
          </View>
        ))}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  groups: { flexGrow: 1, gap: spacing.md },
  group: { flexGrow: 1, minWidth: 84, alignItems: 'stretch' },
  bars: {
    flexDirection: 'row',
    justifyContent: 'center',
    alignItems: 'flex-end',
    minHeight: HEIGHT + 24,
    borderBottomWidth: 1,
    borderBottomColor: colors.border,
  },
  slot: { minWidth: 56, alignItems: 'center' },
  measure: { alignItems: 'center', paddingHorizontal: spacing.xs },
  price: { color: colors.text, fontSize: 11, marginBottom: spacing.xs },
  bar: { width: 24, borderTopLeftRadius: 3, borderTopRightRadius: 3 },
  label: { color: colors.muted, fontSize: 12, textAlign: 'center' },
  legend: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: spacing.md,
    marginTop: spacing.md,
  },
  legendEntry: { flexDirection: 'row', alignItems: 'center', gap: spacing.xs },
  swatch: { width: 10, height: 10, borderRadius: 2 },
  empty: { color: colors.muted, textAlign: 'center', padding: spacing.lg },
});
