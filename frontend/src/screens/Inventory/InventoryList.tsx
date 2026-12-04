import { useState } from 'react';
import { ActivityIndicator, Modal, ScrollView, StyleSheet, Text, View } from 'react-native';
import { Banner } from '../../components/Banner';
import { Button } from '../../components/Button';
import { FilterChip } from '../../components/FilterChip';
import { InventoryRow } from '../../components/InventoryRow';
import { ListOption } from '../../components/ListOption';
import { Screen } from '../../components/Screen';
import { SearchField } from '../../components/SearchField';
import { useResponsive } from '../../hooks/useResponsive';
import { useAppNavigation } from '../../navigation/routes';
import { useCategoryPicker } from '../../hooks/useCategoryPicker';
import { useInventoryItems } from '../../hooks/useInventoryItems';
import { Option } from '../../services/inventoryService';
import { cardRadius, colors, fontSize, shadows, spacing } from '../../theme';
import { itemCount, packLabel } from '../../utils/inventoryFormat';

export function InventoryList() {
  const navigation = useAppNavigation();
  const { isTablet, modalMaxWidth } = useResponsive();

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
      {/* Pin search, filters, and bottom actions while scrolling only the item list */}
      <Screen title="Inventory" scroll={false}>
        {/* On tablets, pair search and filter chips into a single horizontal toolbar */}
        <View
          testID="inventory-toolbar"
          style={[styles.toolbar, isTablet && styles.toolbarTablet]}
        >
          <View style={isTablet ? styles.searchWrapTablet : undefined}>
            <SearchField
              placeholder="Search by name or SKU..."
              value={query}
              onChangeText={setQuery}
            />
          </View>

          <View style={[styles.chips, isTablet && styles.chipsTablet]}>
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
        </View>

        <ScrollView
          testID="inventory-list-scroll"
          style={styles.listScroll}
          contentContainerStyle={styles.list}
          keyboardShouldPersistTaps="handled"
        >
          {error ? <Banner message={error} variant="error" /> : null}

          {loading ? (
            <ActivityIndicator color={colors.primary} style={styles.loader} />
          ) : null}

          {!loading && !error && items.length === 0 ? (
            <Text style={styles.empty}>No items found.</Text>
          ) : null}

          {items.map(item => (
            <View key={item.itemId} testID="inventory-list-item">
              <InventoryRow
                name={packLabel(item.name, item.sku, item.unit)}
                quantity={itemCount(item.quantity)}
                low={item.low}
                onPress={() => navigation.navigate('ItemDetail', { itemId: item.itemId })}
              />
            </View>
          ))}
        </ScrollView>

        <View style={[styles.actions, isTablet && styles.actionsRow]}>
          <View style={isTablet ? styles.actionCell : undefined}>
            <Button title="+ Add item" onPress={() => navigation.navigate('AddEditItem')} />
          </View>
          <View style={isTablet ? styles.actionCell : undefined}>
            <Button
              title="History"
              variant="outline"
              onPress={() => navigation.navigate('InventoryHistory')}
            />
          </View>
          <View style={isTablet ? styles.actionCell : undefined}>
            <Button
              title="Categories"
              variant="outline"
              onPress={() => navigation.navigate('Categories')}
            />
          </View>
        </View>
      </Screen>

      {/* Modal sits outside Screen so it isn't inside the ScrollView */}
      <Modal visible={picker.open} transparent animationType="fade" onRequestClose={picker.closePicker}>
        <View style={styles.overlay}>
          <View
            testID="inventory-category-dialog"
            style={[
              styles.dialog,
              isTablet && styles.dialogTablet,
              isTablet && { maxWidth: modalMaxWidth },
            ]}
          >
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
  toolbar: { marginBottom: spacing.md },
  toolbarTablet: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.md,
  },
  searchWrapTablet: { flex: 1 },
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm },
  chipsTablet: { marginBottom: spacing.md },
  listScroll: { flex: 1 },
  list: { gap: spacing.sm, paddingBottom: spacing.sm },
  actions: { marginTop: spacing.md, gap: spacing.sm },
  actionsRow: { flexDirection: 'row' },
  actionCell: { flex: 1 },
  loader: { marginVertical: spacing.lg },
  empty: { color: colors.muted, textAlign: 'center', marginVertical: spacing.lg },
  overlay: {
    flex: 1,
    justifyContent: 'center',
    padding: spacing.xl,
    backgroundColor: 'rgba(0,0,0,0.4)',
  },
  dialog: {
    width: '100%',
    maxHeight: '80%',
    padding: spacing.lg,
    borderRadius: cardRadius,
    backgroundColor: colors.white,
    ...shadows.elevated,
  },
  dialogTablet: {
    alignSelf: 'center',
  },
  heading: {
    fontSize: fontSize.title,
    fontWeight: '600',
    color: colors.text,
    marginBottom: spacing.lg,
  },
});