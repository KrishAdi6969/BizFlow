import type { RouteProp } from '@react-navigation/native';
import { useEffect, useState, useCallback, useMemo } from 'react';
import { StyleSheet, View } from 'react-native';
import { useFocusEffect, useRoute } from '@react-navigation/native';
import { useAppNavigation } from '../../navigation/routes';
import type { RootStackParamList } from '../../navigation/routes';
import { Banner } from '../../components/Banner';
import { Button } from '../../components/Button';
import { Screen } from '../../components/Screen';
import { SelectField } from '../../components/SelectField';
import { TextField } from '../../components/TextField';
import { TextLink } from '../../components/TextLink';
import { useAuth } from '../../context/AuthContext';
import {
  Auth,
  createItem,
  fetchCategories,
  fetchItem,
  Option,
  SessionExpiredError,
  updateItem,
} from '../../services/inventoryService';
import { spacing } from '../../theme';
import { validateItemCount, validateSku } from '../../utils/stockValidation';

type Errors = {
  name?: string;
  sku?: string;
  category?: string;
  unit?: string;
  quantity?: string;
  minLevel?: string;
};

export function AddEditItem() {
  const navigation = useAppNavigation();
  const route = useRoute<RouteProp<RootStackParamList, 'AddEditItem'>>();
  const itemId: number | undefined = route.params?.itemId;
  const isEdit = itemId !== undefined;
  const { token, businessId, signOut } = useAuth();

  const [name, setName] = useState('');
  const [sku, setSku] = useState('');
  const [category, setCategory] = useState(''); // selected category id, as a string
  const [unit, setUnit] = useState('');
  const [quantity, setQuantity] = useState('');
  const [minLevel, setMinLevel] = useState('');
  const [categories, setCategories] = useState<Option[]>([]);

  const [errors, setErrors] = useState<Errors>({});
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);

  const auth: Auth | null = useMemo(
  () => (token && businessId ? { token, businessId: Number(businessId) } : null),
  [token, businessId],
);

  const handleApiError = useCallback(
  (e: unknown) => {
    setFormError(e instanceof Error ? e.message : 'Could not save the item.');
    if (e instanceof SessionExpiredError) signOut();
  },
  [signOut],
  );

  // Load categories for the dropdown, again on return from the Categories screen so new ones show up
  useFocusEffect(
    useCallback(() => {
      if (!auth) return;
      fetchCategories(auth)
        .then(list => setCategories(Array.isArray(list) ? list : []))
        .catch(handleApiError);
    }, [auth, handleApiError]),
  );

  // Edit mode: fill the form from the API
  useEffect(() => {
    if (!auth || !isEdit) return;
    fetchItem(auth, itemId!)
      .then(item => {
        setName(item.name);
        setSku(item.sku ?? '');
        setCategory(String(item.categoryId));
        setUnit(item.unit);
        setMinLevel(String(item.minLevel));
      })
      .catch(handleApiError);
  }, [auth, isEdit, itemId, handleApiError]);

  const categoryOptions = categories.map(c => ({
    label: c.name,
    value: String(c.id),
  }));

  const handleSave = async () => {
    if (!auth) return;

    const next: Errors = {};
    if (!name.trim()) next.name = 'Required';
    if (!category) next.category = 'Please select a category';
    if (!unit.trim()) next.unit = 'Required';
    next.sku = validateSku(sku.replace(',', '.'));
    if (!isEdit) next.quantity = validateItemCount(quantity);
    next.minLevel = validateItemCount(minLevel);

    const qty = Number(quantity);
    const min = Number(minLevel);

    setErrors(next);
    setFormError('');
    if (Object.values(next).some(Boolean)) return;

    setSaving(true);
    try {
      const input = {
        name: name.trim(),
        sku: Number(sku.replace(',', '.')),
        categoryId: Number(category),
        unit: unit.trim(),
        minLevel: min,
        ...(isEdit ? {} : { quantity: qty }),
      };
      if (isEdit) {
        await updateItem(auth, itemId!, input);
      } else {
        await createItem(auth, input);
      }
      navigation.goBack();
    } catch (e) {
      handleApiError(e);
    } finally {
      setSaving(false);
    }
  };

  return (
    <Screen title={isEdit ? 'Edit item' : 'Add item'} variant="form">
      {formError ? <Banner message={formError} variant="error" /> : null}
      {errors.category ? <Banner message={errors.category} variant="error" /> : null}

      <TextField
        label="Item name"
        value={name}
        onChangeText={setName}
        autoCapitalize="words"
        error={errors.name}
      />

      <SelectField
        label="Category"
        value={category}
        options={categoryOptions}
        onChange={setCategory}
      />
      <TextLink
        title="+ Add category"
        onPress={() => navigation.navigate('Categories')}
        style={styles.addCategory}
      />

      {/* SKU and unit together describe one pack, e.g. 1 + kg = a 1 kg bag */}
      <View style={styles.pack}>
        <View style={styles.sku}>
          <TextField
            label="SKU (pack size)"
            placeholder="e.g. 1"
            value={sku}
            onChangeText={setSku}
            keyboardType="decimal-pad"
            error={errors.sku}
          />
        </View>
        <View style={styles.unit}>
          <TextField
            label="Unit"
            placeholder="e.g. kg, L"
            value={unit}
            onChangeText={setUnit}
            maxLength={10}
            error={errors.unit}
          />
        </View>
      </View>

      {!isEdit ? (
        <TextField
          label="Opening quantity (items)"
          value={quantity}
          onChangeText={setQuantity}
          keyboardType="number-pad"
          error={errors.quantity}
        />
      ) : null}

      <TextField
        label="Min. level (items)"
        value={minLevel}
        onChangeText={setMinLevel}
        keyboardType="number-pad"
        error={errors.minLevel}
      />

      <Button
        title={isEdit ? 'Save changes' : 'Save item'}
        onPress={handleSave}
        loading={saving}
      />
    </Screen>
  );
}

const styles = StyleSheet.create({
  pack: { flexDirection: 'row', gap: spacing.sm },
  sku: { flex: 3 },
  unit: { flex: 2 },
  addCategory: { marginTop: -spacing.xs, marginBottom: spacing.md },
});
