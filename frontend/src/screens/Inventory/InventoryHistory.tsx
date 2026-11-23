import type { RouteProp } from '@react-navigation/native';
import { useCallback, useRef, useState } from 'react';
import { ActivityIndicator, StyleSheet, Text, View } from 'react-native';
import { useFocusEffect, useRoute } from '@react-navigation/native';
import type { RootStackParamList } from '../../navigation/routes';
import { Banner } from '../../components/Banner';
import { Button } from '../../components/Button';
import { FilterChip } from '../../components/FilterChip';
import { Screen } from '../../components/Screen';
import { useAuth } from '../../context/AuthContext';
import { chunkIntoRows, useResponsive } from '../../hooks/useResponsive';
import {
  fetchHistory,
  SessionExpiredError,
  StockHistoryEntry,
  StockTransactionType,
} from '../../services/inventoryService';
import { cardRadius, colors, fontSize, radius, shadows, spacing } from '../../theme';
import { itemCount, packLabel } from '../../utils/inventoryFormat';

const PAGE_SIZE = 50;

const FILTERS: { title: string; type?: StockTransactionType }[] = [
  { title: 'All' },
  { title: 'In', type: 'RECEIVE' },
  { title: 'Out', type: 'REMOVE' },
  { title: 'Adjust', type: 'ADJUST' },
];

const TITLES: Record<StockTransactionType, string> = {
  OPENING: 'Item added',
  RECEIVE: 'Stock received',
  REMOVE: 'Stock removed',
  ADJUST: 'Stock count adjusted',
};

// COUNT_CORRECTION -> Count correction
const humanize = (value: string) => {
  const words = value.toLowerCase().replace(/_/g, ' ');
  return words.charAt(0).toUpperCase() + words.slice(1);
};

const formatMoney = (amount: number) =>
  amount.toLocaleString('en', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

// YYYY-MM-DD -> DD/MM/YYYY
const formatDate = (iso: string) => iso.split('-').reverse().join('/');

/** The extra lines a card shows under the stock level, depending on what happened. */
function details(entry: StockHistoryEntry): string[] {
  const lines: string[] = [];
  if (entry.type === 'RECEIVE') {
    if (entry.supplier) lines.push(`From ${entry.supplier}`);
    if (entry.unitCost !== null) lines.push(`Cost ${formatMoney(Number(entry.unitCost))} per item`);
  } else if (entry.reason) {
    lines.push(`Reason: ${humanize(entry.reason)}`);
  }
  if (entry.note) lines.push(`Note: ${entry.note}`);
  return lines;
}

export function InventoryHistory() {
  const route = useRoute<RouteProp<RootStackParamList, 'InventoryHistory'>>();
  const itemId: number | undefined = route.params?.itemId;
  const itemName: string | undefined = route.params?.itemName;
  const sku: string | null = route.params?.sku ?? null;
  const unit: string = route.params?.unit ?? '';
  const { token, businessId, signOut } = useAuth();
  const { listColumns } = useResponsive();

  const [type, setType] = useState<StockTransactionType | undefined>();
  const [entries, setEntries] = useState<StockHistoryEntry[]>([]);
  const [page, setPage] = useState(0);
  const [hasMore, setHasMore] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const requestId = useRef(0);

  const load = useCallback(
    (nextPage: number) => {
      if (!token || !businessId) return;
      const id = ++requestId.current;
      setLoading(true);

      fetchHistory(
        { token, businessId: Number(businessId) },
        { itemId, type, page: nextPage, size: PAGE_SIZE },
      )
        .then(data => {
          if (id !== requestId.current) return; // a newer request exists
          const list = Array.isArray(data) ? data : [];
          setEntries(current => (nextPage === 0 ? list : [...current, ...list]));
          setPage(nextPage);
          setHasMore(list.length === PAGE_SIZE);
          setError('');
        })
        .catch(e => {
          if (id !== requestId.current) return;
          setError(e.message);
          if (e instanceof SessionExpiredError) signOut();
        })
        .finally(() => {
          if (id === requestId.current) setLoading(false);
        });
    },
    [token, businessId, itemId, type, signOut],
  );

  // First page on open, on return to the screen and whenever the filter changes
  useFocusEffect(
    useCallback(() => {
      load(0);
    }, [load]),
  );

  return (
    <Screen title={itemName ? `History: ${packLabel(itemName, sku, unit)}` : 'Inventory history'}>
      <View style={styles.chips}>
        {FILTERS.map(filter => (
          <FilterChip
            key={filter.title}
            title={filter.title}
            selected={type === filter.type}
            onPress={() => setType(filter.type)}
          />
        ))}
        {/* Transfer needs locations, so it's out of scope for now
        <FilterChip title="Transfer" onPress={() => {}} />
        */}
      </View>

      {error ? <Banner message={error} variant="error" /> : null}

      {!loading && !error && entries.length === 0 ? (
        <Text style={styles.empty}>No transactions yet.</Text>
      ) : null}

      <View style={styles.list}>
        {chunkIntoRows(entries, listColumns).map((row, rowIndex) => (
          <View key={`row-${rowIndex}`} style={styles.gridRow}>
            {row.map((entry, colIndex) => {
              const isLatest = rowIndex === 0 && colIndex === 0;
              return (
                <View key={entry.id} style={styles.gridCell}>
                  <View style={[styles.card, isLatest && styles.latest]}>
                    <View style={styles.header}>
                      <Text style={styles.title}>{TITLES[entry.type]}</Text>
                      <Text
                        style={[
                          styles.change,
                          entry.quantityChange < 0 ? styles.changeNegative : styles.changePositive,
                        ]}
                      >
                        {entry.quantityChange > 0 ? '+' : ''}
                        {itemCount(entry.quantityChange)}
                      </Text>
                    </View>

                    {/* On a single item's history the item is already in the title */}
                    {itemId === undefined ? (
                      <Text style={styles.item}>
                        {packLabel(entry.itemName, entry.sku, entry.unit)}
                      </Text>
                    ) : null}

                    <Text style={styles.stock}>
                      In stock: {entry.quantityBefore} → {itemCount(entry.quantityAfter)}
                    </Text>

                    {details(entry).map(line => (
                      <Text key={line} style={styles.meta}>
                        {line}
                      </Text>
                    ))}

                    <View style={styles.footer}>
                      <Text style={styles.meta}>
                        {formatDate(entry.transactionDate)} · by {entry.recordedBy}
                      </Text>
                      {isLatest ? <Text style={styles.badge}>Latest</Text> : null}
                    </View>
                  </View>
                </View>
              );
            })}
            {/* Pad odd trailing rows on tablets so cards keep equal widths */}
            {row.length < listColumns &&
              Array.from({ length: listColumns - row.length }).map((_, idx) => (
                <View key={`spacer-${idx}`} style={styles.gridCell} />
              ))}
          </View>
        ))}
      </View>

      {loading ? <ActivityIndicator color={colors.primary} style={styles.loader} /> : null}

      {hasMore && !loading ? (
        <Button title="Load more" variant="outline" onPress={() => load(page + 1)} />
      ) : null}
    </Screen>
  );
}

const styles = StyleSheet.create({
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm, marginBottom: spacing.md },
  list: { gap: spacing.sm, marginBottom: spacing.sm },
  gridRow: { flexDirection: 'row', gap: spacing.sm },
  gridCell: { flex: 1 },
  loader: { marginVertical: spacing.lg },
  empty: { color: colors.muted, textAlign: 'center', marginVertical: spacing.lg },
  card: {
    flex: 1,
    padding: spacing.md,
    backgroundColor: colors.white,
    borderWidth: 1,
    borderColor: colors.borderLight,
    borderRadius: cardRadius,
    ...shadows.card,
  },
  latest: { borderColor: colors.primary },
  header: { flexDirection: 'row', justifyContent: 'space-between', gap: spacing.sm },
  title: { fontSize: fontSize.body, color: colors.text, fontWeight: '600', flexShrink: 1 },
  change: { fontSize: fontSize.body, fontWeight: '600' },
  changePositive: { color: colors.primary },
  changeNegative: { color: colors.error },
  item: { fontSize: fontSize.small, color: colors.text, marginTop: 2 },
  stock: { fontSize: fontSize.small, color: colors.text, marginTop: spacing.xs },
  meta: { fontSize: fontSize.small, color: colors.muted, marginTop: 2 },
  footer: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginTop: spacing.xs,
  },
  badge: {
    fontSize: fontSize.small,
    color: colors.primary,
    backgroundColor: colors.primaryLight,
    paddingHorizontal: spacing.sm,
    borderRadius: radius,
    overflow: 'hidden',
  },
});
