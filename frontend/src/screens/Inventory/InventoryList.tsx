import { useCallback, useEffect, useRef, useState } from 'react';
import { ActivityIndicator, Modal, ScrollView, StyleSheet, Text, View } from 'react-native';
import { useFocusEffect } from '@react-navigation/native';
import { useAppNavigation } from '../../navigation/routes';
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
import { itemCount, packLabel } from '../../utils/inventoryFormat';

export function InventoryList() {
  const navigation = useAppNavigation();
  const { token, businessId, signOut } = useAuth();

  const [query, setQuery] = useState('');
  const [lowOnly, setLowOnly] = useState(false);
  const [category, setCategory] = useState<Option | null>(null);

  // Category picker
  const [categories, setCategories] = useState<Option[]>([]);
  const [pickerOpen, setPickerOpen] = useState(false);
  const [categoriesLoading, setCategoriesLoading] = useState(false);
  const [categoriesError, setCategoriesError] = useState('');

  // Items
  const [items, setItems] = useState<Row[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [refresh, setRefresh] = useState(0);

  const requestId = useRef(0);

  // Reload the list when coming back from Add / Edit / Detail
  useFocusEffect(
    useCallback(() => {
      setRefresh(r => r + 1);
    }, []),
  );

  // Load items whenever a filter changes (typing is debounced)
  useEffect(() => {
    if (!token || !businessId) return;
    const id = ++requestId.current;
    setLoading(true);

    const timer = setTimeout(() => {
      fetchItems(
        { token, businessId: Number(businessId) },
        { q: query.trim(), lowOnly, categoryId: category?.id ?? null },
      )
        .then(data => {
          if (id !== requestId.current) return; // a newer request exists
          setItems(Array.isArray(data) ? data : []);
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
    }, 300);

    return () => clearTimeout(timer);
  }, [token, businessId, query, lowOnly, category, refresh, signOut]);

  // Always fetch fresh categories from the backend when the chip is tapped
  const openCategoryPicker = () => {
    setPickerOpen(true);
    if (!token || !businessId) return;

    setCategoriesLoading(true);
    setCategoriesError('');

    fetchCategories({ token, businessId: Number(businessId) })
      .then(list => setCategories(Array.isArray(list) ? list : []))
      .catch(e => {
        setCategoriesError(e.message);
        if (e instanceof SessionExpiredError) signOut();
      })
      .finally(() => setCategoriesLoading(false));
  };

  const closePicker = () => setPickerOpen(false);

  return (
    <>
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
          <FilterChip
            title="Low stock"
            selected={lowOnly}
            onPress={() => setLowOnly(!lowOnly)}
          />
          <FilterChip
            title={category?.name ?? 'Category'}
            selected={category !== null}
            onPress={openCategoryPicker}
          />
          {/* Location is out of scope for now
          <FilterChip title="Location" onPress={() => {}} />
          */}
        </View>

        <View>
          {error ? <Banner message={error} variant="error" /> : null}

          {loading ? (
            <ActivityIndicator color={colors.primary} style={styles.loader} />
          ) : null}

          {!loading && !error && items.length === 0 ? (
            <Text style={styles.empty}>No items found.</Text>
          ) : null}

          {items.map(item => (
            <InventoryRow
              key={item.itemId}
              name={packLabel(item.name, item.sku, item.unit)}
              quantity={itemCount(item.quantity)}
              low={item.low}
              onPress={() => navigation.navigate('ItemDetail', { itemId: item.itemId })}
            />
          ))}
        </View>

        <View style={styles.add}>
          <Button title="+ Add item" onPress={() => navigation.navigate('AddEditItem')} />
        </View>
        <View style={styles.add}>
          <Button
            title="History"
            variant="outline"
            onPress={() => navigation.navigate('InventoryHistory')}
          />
        </View>
        <View style={styles.add}>
          <Button
            title="Categories"
            variant="outline"
            onPress={() => navigation.navigate('Categories')}
          />
        </View>
      </Screen>

      {/* Modal sits outside Screen so it isn't inside the ScrollView */}
      <Modal visible={pickerOpen} transparent animationType="fade" onRequestClose={closePicker}>
        <View style={styles.overlay}>
          <View style={styles.dialog}>
            <Text style={styles.heading}>Category</Text>

            {categoriesError ? <Banner message={categoriesError} variant="error" /> : null}

            {categoriesLoading ? (
              <ActivityIndicator color={colors.primary} style={styles.loader} />
            ) : (
              <ScrollView>
                <ListOption
                  title="All categories"
                  onPress={() => {
                    setCategory(null);
                    closePicker();
                  }}
                />
                {categories.map(c => (
                  <ListOption
                    key={c.id}
                    title={c.name}
                    onPress={() => {
                      setCategory(c);
                      closePicker();
                    }}
                  />
                ))}
                {categories.length === 0 && !categoriesError ? (
                  <Text style={styles.empty}>No categories yet.</Text>
                ) : null}
              </ScrollView>
            )}

            <Button title="Cancel" variant="outline" onPress={closePicker} />
          </View>
        </View>
      </Modal>
    </>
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