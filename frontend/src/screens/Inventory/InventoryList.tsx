// src/screens/Inventory/InventoryList.tsx
import { useEffect, useState } from 'react';
import { ActivityIndicator, Modal, ScrollView, StyleSheet, Text, View } from 'react-native';
import { useNavigation } from '@react-navigation/native';
import { Banner } from '../../components/Banner';
import { Button } from '../../components/Button';
import { FilterChip } from '../../components/FilterChip';
import { InventoryRow } from '../../components/InventoryRow';
import { ListOption } from '../../components/ListOption';
import { Screen } from '../../components/Screen';
import { SearchField } from '../../components/SearchField';
 // import { useAuth } from '../../context/AuthContext'; // adjust to your hook's real name
import {
  fetchCategories,
  fetchItems,
  InventoryRow as Row,
  Option,
} from '../../services/inventoryService';
import { colors, fontSize, radius, spacing } from '../../theme';

const BUSINESS_ID = 1; // TEMPORARY: replace once the backend reads it from the token

export function InventoryList() {
  const navigation = useNavigation<any>();
  // const { token } = useAuth();
  const token = 'eyJhbGciOiJIUzUxMiJ9.eyJpc3MiOiIyIiwic3ViIjoidGVzdEBnbWFpbC5jb20iLCJpYXQiOjE3OTI2MzAyMTksImV4cCI6MTc5MjYzMTExOX0.BhuDsArsWoqFJ3qWYw9AC8moPG5YJfhBZC9zdr7Zr-vnSvtk6NiJ7jDRoeTjhhV2O_ugb6PM7-5YKWs70xx_fA';

  const [query, setQuery] = useState('');
  const [lowOnly, setLowOnly] = useState(false);
  const [category, setCategory] = useState<Option | null>(null);
  const [categories, setCategories] = useState<Option[]>([]);
  const [pickerOpen, setPickerOpen] = useState(false);

  const [items, setItems] = useState<Row[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // Load categories once
  useEffect(() => {
    if (!token) return;
    fetchCategories(token, BUSINESS_ID).then(setCategories).catch(() => {});
  }, [token]);

  // Load items whenever a filter changes (search is debounced)
  useEffect(() => {
    if (!token) return;
    let cancelled = false;
    setLoading(true);

    const timer = setTimeout(() => {
      fetchItems(token, BUSINESS_ID, {
        q: query.trim(),
        lowOnly,
        categoryId: category?.id ?? null,
      })
        .then(data => {
          if (cancelled) return;
          setItems(data);
          setError('');
        })
        .catch(e => !cancelled && setError(e.message))
        .finally(() => !cancelled && setLoading(false));
    }, 300);

    return () => {
      cancelled = true;
      clearTimeout(timer);
    };
  }, [token, query, lowOnly, category]);

  return (
    <Screen title="Inventory">
      <SearchField placeholder="Search items..." value={query} onChangeText={setQuery} />

      <View style={styles.chips}>
        <FilterChip
          title="All"
          selected={!lowOnly && !category}
          onPress={() => { setLowOnly(false); setCategory(null); }}
        />

        <FilterChip title="Low stock" selected={lowOnly} onPress={() => setLowOnly(!lowOnly)} />

        <FilterChip
          title={category?.name ?? 'Category'}
          selected={category !== null}
          onPress={() => setPickerOpen(true)}
        />

        <FilterChip title="Location" onPress={() => {}} />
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

      <Modal visible={pickerOpen} transparent animationType="fade" onRequestClose={() => setPickerOpen(false)}>
        <View style={styles.overlay}>
          <View style={styles.dialog}>
            <Text style={styles.heading}>Category</Text>
            <ScrollView>
              <ListOption title="All categories" onPress={() => { setCategory(null); setPickerOpen(false); }} />
              {categories.map(c => (
                <ListOption key={c.id} title={c.name} onPress={() => { setCategory(c); setPickerOpen(false); }} />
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
  overlay: { flex: 1, justifyContent: 'center', padding: spacing.xl, backgroundColor: 'rgba(0,0,0,0.4)' },
  dialog: { maxHeight: '80%', padding: spacing.lg, borderRadius: radius, backgroundColor: colors.white },
  heading: { fontSize: fontSize.title, fontWeight: '600', color: colors.text, marginBottom: spacing.lg },
});