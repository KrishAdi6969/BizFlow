import { useCallback, useRef, useState } from 'react';
import { ActivityIndicator, StyleSheet, Text, View } from 'react-native';
import { useFocusEffect, useRoute } from '@react-navigation/native';
import { Banner } from '../../components/Banner';
import { Button } from '../../components/Button';
import { FilterChip } from '../../components/FilterChip';
import { Screen } from '../../components/Screen';
import { useAuth } from '../../context/AuthContext';
import {
  fetchHistory,
  SessionExpiredError,
  StockHistoryEntry,
  StockTransactionType,
} from '../../services/inventoryService';
import { colors, fontSize, radius, spacing } from '../../theme';

const PAGE_SIZE = 50;

const FILTERS: { title: string; type?: StockTransactionType }[] = [
  { title: 'All' },
  { title: 'In', type: 'RECEIVE' },
  { title: 'Out', type: 'REMOVE' },
  { title: 'Adjust', type: 'ADJUST' },
];

// COUNT_CORRECTION -> count correction
const humanize = (value: string) => value.toLowerCase().replace(/_/g, ' ');

function describe(entry: StockHistoryEntry): string {
  switch (entry.type) {
    case 'RECEIVE':
      return entry.supplier ? `Received from ${entry.supplier}` : 'Received';
    case 'REMOVE':
      return entry.reason ? `Removed (${humanize(entry.reason)})` : 'Removed';
    case 'ADJUST':
      return entry.reason ? `Adjusted (${humanize(entry.reason)})` : 'Adjusted';
  }
}

// YYYY-MM-DD -> DD/MM/YYYY
const formatDate = (iso: string) => iso.split('-').reverse().join('/');

const formatRecordedAt = (iso: string) => {
  const d = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${pad(d.getDate())}/${pad(d.getMonth() + 1)} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
};

export function InventoryHistory() {
  const route = useRoute<any>();
  const itemId: number | undefined = route.params?.itemId;
  const itemName: string | undefined = route.params?.itemName;
  const { token, businessId, signOut } = useAuth();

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
    <Screen title={itemName ? `History - ${itemName}` : 'Inventory history'}>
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

      {entries.map((entry, index) => (
        <View key={entry.id} style={[styles.row, index === 0 && styles.latest]}>
          <View style={styles.details}>
            <Text style={styles.title}>
              {formatDate(entry.transactionDate)} {describe(entry)}
            </Text>
            {itemId === undefined ? <Text style={styles.item}>{entry.itemName}</Text> : null}
            <Text style={styles.meta}>
              {entry.recordedBy} · {formatRecordedAt(entry.createdAt)}
              {index === 0 ? ' · Latest' : ''}
            </Text>
            {entry.note ? <Text style={styles.meta}>{entry.note}</Text> : null}
          </View>
          <Text
            style={[
              styles.quantity,
              { color: entry.quantityChange < 0 ? colors.error : colors.primary },
            ]}
          >
            {entry.quantityChange > 0 ? '+' : ''}
            {entry.quantityChange} {entry.unit}
          </Text>
        </View>
      ))}

      {loading ? <ActivityIndicator color={colors.primary} style={styles.loader} /> : null}

      {hasMore && !loading ? (
        <Button title="Load more" variant="outline" onPress={() => load(page + 1)} />
      ) : null}
    </Screen>
  );
}

const styles = StyleSheet.create({
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm, marginBottom: spacing.md },
  loader: { marginVertical: spacing.lg },
  empty: { color: colors.muted, textAlign: 'center', marginVertical: spacing.lg },
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.sm,
    padding: spacing.md,
    marginBottom: spacing.sm,
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: radius,
  },
  latest: { borderColor: colors.primary, backgroundColor: colors.primaryLight },
  details: { flex: 1 },
  title: { fontSize: fontSize.body, color: colors.text, fontWeight: '500' },
  item: { fontSize: fontSize.small, color: colors.text },
  meta: { fontSize: fontSize.small, color: colors.muted, marginTop: 2 },
  quantity: { fontSize: fontSize.body, fontWeight: '600' },
});
