import { useEffect, useState, useCallback, useMemo } from 'react';
import { useNavigation, useRoute } from '@react-navigation/native';
import { Banner } from '../../components/Banner';
import { Button } from '../../components/Button';
import { Screen } from '../../components/Screen';
import { SelectField } from '../../components/SelectField';
import { TextField } from '../../components/TextField';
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

type Errors = {
  name?: string;
  category?: string;
  unit?: string;
  quantity?: string;
  minLevel?: string;
};

export function AddEditItem() {
  const navigation = useNavigation<any>();
  const route = useRoute<any>();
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
  (e: any) => {
    setFormError(e.message);
    if (e instanceof SessionExpiredError) signOut();
  },
  [signOut],
  );

  // Load categories for the dropdown
  useEffect(() => {
    if (!auth) return;
    fetchCategories(auth)
      .then(list => setCategories(Array.isArray(list) ? list : []))
      .catch(handleApiError);
  }, [auth, handleApiError]);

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

    const qty = Number(quantity.replace(',', '.'));
    if (!isEdit && (quantity.trim() === '' || Number.isNaN(qty) || qty < 0)) {
      next.quantity = 'Must be 0 or more';
    }

    const min = Number(minLevel.replace(',', '.'));
    if (minLevel.trim() === '' || Number.isNaN(min) || min < 0) {
      next.minLevel = 'Must be 0 or more';
    }

    setErrors(next);
    setFormError('');
    if (Object.keys(next).length > 0) return;

    setSaving(true);
    try {
      const input = {
        name: name.trim(),
        sku: sku.trim() || undefined,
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
    <Screen title={isEdit ? 'Edit item' : 'Add item'}>
      {formError ? <Banner message={formError} variant="error" /> : null}
      {errors.category ? <Banner message={errors.category} variant="error" /> : null}

      <TextField
        label="Item name"
        value={name}
        onChangeText={setName}
        autoCapitalize="words"
        error={errors.name}
      />

      <TextField
        label="SKU"
        value={sku}
        onChangeText={setSku}
        autoCapitalize="characters"
      />

      <SelectField
        label="Category"
        value={category}
        options={categoryOptions}
        onChange={setCategory}
      />

      <TextField
        label="Unit"
        placeholder="e.g. kg, L, pc"
        value={unit}
        onChangeText={setUnit}
        maxLength={10}
        error={errors.unit}
      />

      {!isEdit ? (
        <TextField
          label="Opening quantity"
          value={quantity}
          onChangeText={setQuantity}
          keyboardType="decimal-pad"
          error={errors.quantity}
        />
      ) : null}

      <TextField
        label="Min. level"
        value={minLevel}
        onChangeText={setMinLevel}
        keyboardType="decimal-pad"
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