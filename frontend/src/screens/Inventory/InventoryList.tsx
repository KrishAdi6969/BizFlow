import { useCallback, useEffect, useState } from 'react';
import { ActivityIndicator, Modal, ScrollView, StyleSheet, Text, View } from 'react-native';
import { useFocusEffect, useNavigation } from '@react-navigation/native';
import { Banner } from '../../components/Banner';
import { Button } from '../../components/Button';
import { FilterChip } from '../../components/FilterChip';
import { InventoryRow } from '../../components/InventoryRow';
import { ListOption } from '../../components/ListOption';
import { Screen } from '../../components/Screen';
import { SearchField } from '../../components/SearchField';
import { useAuth } from '../../context/AuthContext';
import {
  fetchCategories,
  fetchItems,
  InventoryRow as Row,
  Option,
  SessionExpiredError,
} from '../../services/inventoryService';
import { colors, fontSize, radius, spacing } from '../../theme';

export function InventoryList() {
  const navigation = useNavigation<any>();
  const { token, businessId, signOut } = useAuth();

  const [query, setQuery] = useState('');
  const [lowOnly, setLowOnly] = useState(false);
  const [category, setCategory] = useState<Option | null>(null);
  const [categories, setCategories] = useState<Option[]>([]);
  const [pickerOpen, setPickerOpen] = useState(false);

  const [items, setItems] = useState<Row[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [refresh, setRefresh] = useState(0);

  // Reload when coming back from Add/Edit so changes show up
  useFocusEffect(
    useCallback(() => {
      setRefresh(r => r + 1);
    }, []),
  );

  // Load categories once
  useEffect(() => {
    if (!token || !businessId) return;
    fetchCategories({ token, businessId: Number(businessId) })
      .then(setCategories)
      .catch(() => {});
  }, [token, businessId]);

  // Load items whenever a filter changes (search is debounced)
  useEffect(() => {
    if (!token || !businessId) return;
    let cancelled = false;
    setLoading(true);

    const timer = setTimeout(() => {
      fetchItems(
        { token, businessId: Number(businessId) },
        { q: query.trim(), lowOnly, categoryId: category?.id ?? null },
      )
        .then(data => {
          if (cancelled) return;
          setItems(data);
          setError('');
        })
        .catch(e => {
          if (cancelled) return;
          setError(e.message);
          if (e instanceof SessionExpiredError) signOut();
        })
        .finally(() => !cancelled && setLoading(false));
    }, 300);

    return () => {
      cancelled = true;
      clearTimeout(timer);
    };
  }, [token, businessId, query, lowOnly, category, refresh]);

  return (
    <Screen title="Inventory">
      <SearchField
        placeholder="Search by name or SKU..."
        value={query}
        onChangeText={setQuery}
      />

      <View style={styles.chips}>
        <FilterChip
          title="All"
          selected={!lowOnly && !category}
          onPress={() => {
            setLowOnly(false);
            setCategory(null);
          }}
        />
        <FilterChip title="Low stock" selected={lowOnly} onPress={() => setLowOnly(!lowOnly)} />
        <FilterChip
          title={category?.name ?? 'Category'}
          selected={category !== null}
          onPress={() => setPickerOpen(true)}
        />
        
        {/* Location is out of scope for now
        <FilterChip title="Location" onPress={() => {}} />
        */}
      </View>

      {error ? <Banner message={error} variant="error" /> : null}
      {loading && <ActivityIndicator color={colors.primary} style={styles.loader} />}

      {!loading && !error && items.length === 0 && (
        <Text style={styles.empty}>No items found.</Text>
      )}

      {items.map(item => (
        <InventoryRow
          key={item.itemId}
          name={item.name}
          quantity={`${item.quantity} ${item.unit}`}
          low={item.low}
          onPress={() => navigation.navigate('ItemDetail', { itemId: item.itemId })}
        />
      ))}

      <View style={styles.add}>
        <Button title="+ Add item" onPress={() => navigation.navigate('AddEditItem')} />
      </View>

      <Modal
        visible={pickerOpen}
        transparent
        animationType="fade"
        onRequestClose={() => setPickerOpen(false)}
      >
        <View style={styles.overlay}>
          <View style={styles.dialog}>
            <Text style={styles.heading}>Category</Text>
            <ScrollView>
              <ListOption
                title="All categories"
                onPress={() => {
                  setCategory(null);
                  setPickerOpen(false);
                }}
              />
              {categories.map(c => (
                <ListOption
                  key={c.id}
                  title={c.name}
                  onPress={() => {
                    setCategory(c);
                    setPickerOpen(false);
                  }}
                />
              ))}
            </ScrollView>
            <Button title="Cancel" variant="outline" onPress={() => setPickerOpen(false)} />
          </View>
        </View>
      </Modal>
    </Screen>
  );
}

const styles = StyleSheet.create({
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm, marginBottom: spacing.md },
  add: { marginTop: spacing.sm },
  loader: { marginVertical: spacing.lg },
  empty: { color: colors.muted, textAlign: 'center', marginVertical: spacing.lg },
  overlay: {
    flex: 1,
    justifyContent: 'center',
    padding: spacing.xl,
    backgroundColor: 'rgba(0,0,0,0.4)',
  },
  dialog: {
    maxHeight: '80%',
    padding: spacing.lg,
    borderRadius: radius,
    backgroundColor: colors.white,
  },
  heading: {
    fontSize: fontSize.title,
    fontWeight: '600',
    color: colors.text,
    marginBottom: spacing.lg,
  },
});