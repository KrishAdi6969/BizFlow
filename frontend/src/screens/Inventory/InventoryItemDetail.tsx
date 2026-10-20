// src/screens/ItemDetailScreen.tsx
import { StyleSheet, View } from 'react-native';
// import { useNavigation, useRoute, RouteProp } from '@react-navigation/native';
import { Button } from '../../components/Button';
import { DetailRow } from '../../components/DetailRow';
import { Screen } from '../../components/Screen';
import { spacing } from '../../theme';

// type RouteParams = { ItemDetail: { itemId: string } };

// Placeholder data until the backend is connected
const ITEM = {
  name: 'Flour',
  sku: 'FL-001',
  category: 'Dry goods',
  quantity: 3,
  minLevel: 10,
  unit: 'kg',
  location: 'Main store',
};

export function InventoryItemDetail() {
  // const navigation = useNavigation<any>();
  // const { params } = useRoute<RouteProp<RouteParams, 'ItemDetail'>>();
  // TODO: fetch the item by params.itemId once the API exists
  const item = ITEM;
  const low = item.quantity < item.minLevel;

  return (
    <Screen title={item.name}>
      <DetailRow label="SKU" value={item.sku} />
      <DetailRow label="Category" value={item.category} />
      <DetailRow label="Quantity" value={`${item.quantity} ${item.unit}`} warning={low} />
      <DetailRow label="Min. level" value={`${item.minLevel} ${item.unit}`} />
      <DetailRow label="Location" value={item.location} />

      <View style={styles.actions}>
        <View style={styles.actionRow}>
          <View style={styles.cell}><Button title="Edit" variant="outline" onPress={() => {}} /></View>
          <View style={styles.cell}><Button title="Receive" variant="outline" onPress={() => {}} /></View>
          <View style={styles.cell}><Button title="Stock out" variant="outline" onPress={() => {}} /></View>
        </View>
        <View style={styles.actionRow}>
          <View style={styles.cell}><Button title="Transfer" variant="outline" onPress={() => {}} /></View>
          <View style={styles.cell}><Button title="Adjust" variant="outline" onPress={() => {}} /></View>
          <View style={styles.cell}><Button title="History" variant="outline" onPress={() => {}} /></View>
        </View>
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  actions: { marginTop: spacing.lg, gap: spacing.sm },
  actionRow: { flexDirection: 'row', gap: spacing.sm },
  cell: { flex: 1 },
});