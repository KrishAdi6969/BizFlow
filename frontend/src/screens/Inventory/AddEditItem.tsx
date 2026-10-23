import { useEffect, useState } from 'react';
import { useNavigation, useRoute } from '@react-navigation/native';
import { Banner } from '../../components/Banner';
import { Button } from '../../components/Button';
import { Screen } from '../../components/Screen';
// import { SelectField } from '../../components/SelectField'; // dropdowns disabled for now
import { TextField } from '../../components/TextField';
import { useAuth } from '../../context/AuthContext';
import {
  createItem,
  fetchCategories,
  fetchItem,
  SessionExpiredError,
  updateItem,
} from '../../services/inventoryService';

/* Dropdown options, disabled for now
const UNITS = [
  { label: 'kg', value: 'kg' },
  { label: 'L', value: 'L' },
  { label: 'pc', value: 'pc' },
];
// Categories will come from fetchCategories(...) mapped to { label, value }
*/

/* Location is out of scope for now
const LOCATIONS = [
  { label: 'Main store', value: 'main' },
  { label: 'Back', value: 'back' },
];
*/

type Errors = { name?: string; quantity?: string; minLevel?: string };

export function AddEditItem() {
  const navigation = useNavigation<any>();
  const route = useRoute<any>();
  const itemId: number | undefined = route.params?.itemId;
  const isEdit = itemId !== undefined;
  const { token, businessId, signOut } = useAuth();

  const [name, setName] = useState('');
  const [sku, setSku] = useState('');
  const [quantity, setQuantity] = useState('');
  const [minLevel, setMinLevel] = useState('');
  // Category and unit have no dropdown yet, so they hold defaults.
  // Edit mode overwrites them with the item's real values so they stay unchanged.
  const [categoryId, setCategoryId] = useState<number | null>(null);
  const [unit, setUnit] = useState('kg');
  // const [location, setLocation] = useState('');

  const [errors, setErrors] = useState<Errors>({});
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);

  const auth = token && businessId ? { token, businessId: Number(businessId) } : null;

  const handleApiError = (e: any) => {
    setFormError(e.message);
    if (e instanceof SessionExpiredError) signOut();
  };

  // Add mode: default to the business's first category (the backend requires one)
  useEffect(() => {
    if (!auth || isEdit) return;
    fetchCategories(auth)
      .then(list => {
        if (list.length > 0) setCategoryId(list[0].id);
        else setFormError('Create a category first: the backend requires one.');
      })
      .catch(handleApiError);
  }, [token, businessId, isEdit]);

  // Edit mode: prefill from the API
  useEffect(() => {
    if (!auth || !isEdit) return;
    fetchItem(auth, itemId!)
      .then(item => {
        setName(item.name);
        setSku(item.sku ?? '');
        setMinLevel(String(item.minLevel));
        setCategoryId(item.categoryId);
        setUnit(item.unit);
      })
      .catch(handleApiError);
  }, [token, businessId, itemId]);

  const handleSave = async () => {
    if (!auth) return;

    const next: Errors = {};
    if (!name.trim()) next.name = 'Required';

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

    if (categoryId === null) {
      setFormError('No category available. Create one first.');
      return;
    }

    setSaving(true);
    try {
      const input = {
        name: name.trim(),
        sku: sku.trim() || undefined,
        categoryId,
        unit,
        minLevel: min,
        ...(isEdit ? {} : { quantity: qty }),
      };
      if (isEdit) await updateItem(auth, itemId!, input);
      else await createItem(auth, input);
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

      <TextField
        label="Item name"
        value={name}
        onChangeText={setName}
        autoCapitalize="words"
        error={errors.name}
      />
      <TextField label="SKU" value={sku} onChangeText={setSku} autoCapitalize="characters" />

      {/* Category dropdown, disabled for now
      <SelectField
        label="Category"
        value={category}
        options={CATEGORIES}
        onChange={setCategory}
        placeholder="Select"
      />
      */}

      {/* Unit dropdown, disabled for now
      <SelectField label="Unit" value={unit} options={UNITS} onChange={setUnit} />
      */}

      {!isEdit && (
        <TextField
          label="Opening quantity"
          value={quantity}
          onChangeText={setQuantity}
          keyboardType="decimal-pad"
          error={errors.quantity}
        />
      )}

      <TextField
        label="Min. level"
        value={minLevel}
        onChangeText={setMinLevel}
        keyboardType="decimal-pad"
        error={errors.minLevel}
      />

      {/* Location dropdown, out of scope for now
      <SelectField
        label="Location"
        value={location}
        options={LOCATIONS}
        onChange={setLocation}
        placeholder="Select"
      />
      */}

      <Button
        title={isEdit ? 'Save changes' : 'Save item'}
        onPress={handleSave}
        loading={saving}
      />
    </Screen>
  );
}