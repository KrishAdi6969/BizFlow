import type { RouteProp } from '@react-navigation/native';
import { useCallback, useState } from 'react';
import { ActivityIndicator, StyleSheet, View } from 'react-native';
import { useFocusEffect, useRoute } from '@react-navigation/native';
import { useAppNavigation } from '../../navigation/routes';
import type { RootStackParamList } from '../../navigation/routes';
import { Banner } from '../../components/Banner';
import { Button } from '../../components/Button';
import { DetailRow } from '../../components/DetailRow';
import { Screen } from '../../components/Screen';
import { useAuth } from '../../context/AuthContext';
import { fetchItem, ItemDetail, SessionExpiredError } from '../../services/inventoryService';
import { cardRadius, colors, shadows, spacing } from '../../theme';
import { itemCount, skuLabel } from '../../utils/inventoryFormat';

export function InventoryItemDetail() {
  const navigation = useAppNavigation();
  const route = useRoute<RouteProp<RootStackParamList, 'ItemDetail'>>();
  const itemId: number = route.params.itemId;
  const { token, businessId, signOut } = useAuth();

  const [item, setItem] = useState<ItemDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // Reload on focus so edits show up after going back
  useFocusEffect(
    useCallback(() => {
      if (!token || !businessId) return;
      let cancelled = false;
      setLoading(true);

      fetchItem({ token, businessId: Number(businessId) }, itemId)
        .then(data => {
          if (cancelled) return;
          setItem(data);
          setError('');
        })
        .catch(e => {
          if (cancelled) return;
          setError(e.message);
          if (e instanceof SessionExpiredError) signOut();
        })
        .finally(() => !cancelled && setLoading(false));

      return () => {
        cancelled = true;
      };
    }, [token, businessId, itemId, signOut]),
  );

  return (
    <Screen title={item?.name ?? 'Item'}>
      {error ? <Banner message={error} variant="error" /> : null}
      {loading && !item && <ActivityIndicator color={colors.primary} style={styles.loader} />}

      {item && (
        <>
          <View style={styles.detailCard}>
            <DetailRow label="SKU" value={skuLabel(item.sku, item.unit) ?? '-'} />
            <DetailRow label="Category" value={item.categoryName} />
            <DetailRow label="Quantity" value={itemCount(item.quantity)} warning={item.low} />
            <DetailRow label="Min. level" value={itemCount(item.minLevel)} />
            {/* Location is out of scope for now
            <DetailRow label="Location" value={item.location} />
            */}
          </View>

          <View style={styles.actions}>
            <View style={styles.row}>
              <View style={styles.cell}>
                <Button
                  title="Edit"
                  variant="outline"
                  onPress={() => navigation.navigate('AddEditItem', { itemId: item.id })}
                />
              </View>
              <View style={styles.cell}>
                <Button
                  title="Receive"
                  variant="outline"
                  onPress={() =>
                    navigation.navigate('ReceiveStock', {
                      itemId: item.id,
                      itemName: item.name,
                      sku: item.sku,
                      unit: item.unit,
                    })
                  }
                />
              </View>
              {/* Stock out only applies when there is stock to remove */}
              <View style={styles.cell}>
                {item.quantity > 0 ? (
                  <Button
                    title="Stock out"
                    variant="outline"
                    onPress={() =>
                      navigation.navigate('RemoveStock', {
                        itemId: item.id,
                        itemName: item.name,
                        sku: item.sku,
                        unit: item.unit,
                        available: item.quantity,
                      })
                    }
                  />
                ) : null}
              </View>
            </View>
            <View style={styles.row}>
              {/* Transfer needs locations, so it's out of scope for now
              <View style={styles.cell}>
                <Button title="Transfer" variant="outline" onPress={() => {}} />
              </View>
              */}
              <View style={styles.cell}>
                <Button
                  title="Adjust"
                  variant="outline"
                  onPress={() =>
                    navigation.navigate('AdjustStock', {
                      itemId: item.id,
                      itemName: item.name,
                      sku: item.sku,
                      unit: item.unit,
                      current: item.quantity,
                    })
                  }
                />
              </View>
              <View style={styles.cell}>
                <Button
                  title="History"
                  variant="outline"
                  onPress={() =>
                    navigation.navigate('InventoryHistory', {
                      itemId: item.id,
                      itemName: item.name,
                      sku: item.sku,
                      unit: item.unit,
                    })
                  }
                />
              </View>
              <View style={styles.cell} />
            </View>
          </View>
        </>
      )}
    </Screen>
  );
}

const styles = StyleSheet.create({
  loader: { marginVertical: spacing.lg },
  detailCard: {
    backgroundColor: colors.white,
    borderWidth: 1,
    borderColor: colors.borderLight,
    borderRadius: cardRadius,
    paddingHorizontal: spacing.lg,
    paddingVertical: spacing.sm,
    ...shadows.card,
  },
  actions: { marginTop: spacing.lg, gap: spacing.sm },
  row: { flexDirection: 'row', gap: spacing.sm },
  cell: { flex: 1 },
});