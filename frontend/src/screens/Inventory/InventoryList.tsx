// src/screens/InventoryScreen.tsx
import { useState } from 'react';
import { StyleSheet, View } from 'react-native';
import { Button } from '../../components/Button';
import { FilterChip } from '../../components/FilterChip';
import { InventoryRow } from '../../components/InventoryRow';
import { Screen } from '../../components/Screen';
import { SearchField } from '../../components/SearchField';
import { spacing } from '../../theme';
import { useNavigation } from '@react-navigation/native';

type Filter = 'all' | 'low';

// Placeholder data until the backend is connected
const ITEMS = [
  { id: '1', name: 'Flour - Main store', quantity: '3 kg', low: true },
  { id: '2', name: 'Olive oil - Back', quantity: '12 L', low: false },
  { id: '3', name: 'Napkins - Main', quantity: '400 pc', low: false },
  { id: '4', name: 'Sugar - Main', quantity: '2 kg', low: true },
];

export function InventoryList() {
  const navigation = useNavigation<any>();
  const [query, setQuery] = useState('');
  const [filter, setFilter] = useState<Filter>('all');

  const visible = ITEMS.filter(
    item =>
      item.name.toLowerCase().includes(query.trim().toLowerCase()) &&
      (filter === 'all' || item.low),
  );

  return (
    <Screen title="Inventory">
      <SearchField
        placeholder="Search items..."
        value={query}
        onChangeText={setQuery}
      />

      <View style={styles.chips}>
        <FilterChip title="All" selected={filter === 'all'} onPress={() => setFilter('all')} />
        <FilterChip title="Low stock" selected={filter === 'low'} onPress={() => setFilter('low')} />
        {/* TODO: Category and Location need backend data; likely open a SelectField modal */}
        <FilterChip title="Category" onPress={() => {}} />
        <FilterChip title="Location" onPress={() => {}} />
      </View>

      {visible.map(item => (
        <InventoryRow
          key={item.id}
          name={item.name}
          quantity={item.quantity}
          low={item.low}
          onPress={() => navigation.navigate('ItemDetail', { itemId: item.id })} // TODO: open item details
        />
      ))}

      <View style={styles.add}>
        <Button title="+ Add item" onPress={() => navigation.navigate('AddEditItem')} /> {/* TODO: navigate to Add Item */}
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm, marginBottom: spacing.md },
  add: { marginTop: spacing.sm },
});