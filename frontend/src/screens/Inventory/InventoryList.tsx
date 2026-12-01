import { useState } from 'react';
import { ActivityIndicator, Modal, ScrollView, StyleSheet, Text, View } from 'react-native';
import { Banner } from '../../components/Banner';
import { Button } from '../../components/Button';
import { FilterChip } from '../../components/FilterChip';
import { InventoryRow } from '../../components/InventoryRow';
import { ListOption } from '../../components/ListOption';
import { Screen } from '../../components/Screen';
import { SearchField } from '../../components/SearchField';
import { useAppNavigation } from '../../navigation/routes';
import { useCategoryPicker } from '../../hooks/useCategoryPicker';
import { useInventoryItems } from '../../hooks/useInventoryItems';
import { Option } from '../../services/inventoryService';
import { colors, fontSize, radius, spacing } from '../../theme';
import { itemCount, packLabel } from '../../utils/inventoryFormat';

export function InventoryList() {
  const navigation = useAppNavigation();

  // Filters
  const [query, setQuery] = useState('');
  const [lowOnly, setLowOnly] = useState(false);
  const [category, setCategory] = useState<Option | null>(null);

  const picker = useCategoryPicker();
  const { items, loading, error } = useInventoryItems({ query, lowOnly, category });

  const selectCategory = (next: Option | null) => {
    setCategory(next);
    picker.closePicker();
  };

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
            onPress={picker.openPicker}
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
      <Modal visible={picker.open} transparent animationType="fade" onRequestClose={picker.closePicker}>
        <View style={styles.overlay}>
          <View style={styles.dialog}>
            <Text style={styles.heading}>Category</Text>

            {picker.error ? <Banner message={picker.error} variant="error" /> : null}

            {picker.loading ? (
              <ActivityIndicator color={colors.primary} style={styles.loader} />
            ) : (
              <ScrollView>
                <ListOption
                  title="All categories"
                  onPress={() => selectCategory(null)}
                />
                {picker.categories.map(c => (
                  <ListOption
                    key={c.id}
                    title={c.name}
                    onPress={() => selectCategory(c)}
                  />
                ))}
                {picker.categories.length === 0 && !picker.error ? (
                  <Text style={styles.empty}>No categories yet.</Text>
                ) : null}
              </ScrollView>
            )}

            <Button title="Cancel" variant="outline" onPress={picker.closePicker} />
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