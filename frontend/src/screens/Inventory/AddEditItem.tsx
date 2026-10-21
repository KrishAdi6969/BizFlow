// src/screens/AddItemScreen.tsx
import { useState } from 'react';
import { useNavigation } from '@react-navigation/native';
import { Button } from '../../components/Button';
import { Screen } from '../../components/Screen';
import { SelectField } from '../../components/SelectField';
import { TextField } from '../../components/TextField';

// Placeholder options until the backend provides them
const CATEGORIES = [
  { label: 'Dry goods', value: 'dry-goods' },
  { label: 'Oils', value: 'oils' },
  { label: 'Supplies', value: 'supplies' },
];
const UNITS = [
  { label: 'kg', value: 'kg' },
  { label: 'L', value: 'L' },
  { label: 'pc', value: 'pc' },
];
const LOCATIONS = [
  { label: 'Main store', value: 'main' },
  { label: 'Back', value: 'back' },
];

export function AddEditItem() {
  const navigation = useNavigation<any>();
  const [name, setName] = useState('');
  const [sku, setSku] = useState('');
  const [category, setCategory] = useState('');
  const [unit, setUnit] = useState('kg');
  const [quantity, setQuantity] = useState('');
  const [minLevel, setMinLevel] = useState('');
  const [location, setLocation] = useState('');
  const [errors, setErrors] = useState<{ name?: string; quantity?: string }>({});
  const [saving, setSaving] = useState(false);

  const handleSave = async () => {
    const next: typeof errors = {};
    if (!name.trim()) next.name = 'Required';
    const qty = Number(quantity);
    if (quantity.trim() === '' || Number.isNaN(qty) || qty < 0) {
      next.quantity = 'Must be 0 or more';
    }
    setErrors(next);
    if (Object.keys(next).length > 0) return;

    setSaving(true);
    // TODO: call the backend to create the item
    setSaving(false);
    navigation.goBack();
  };

  return (
    <Screen title="Add item">
      <TextField
        label="Item name"
        value={name}
        onChangeText={setName}
        autoCapitalize="words"
        error={errors.name}
      />
      <TextField label="SKU" value={sku} onChangeText={setSku} autoCapitalize="characters" />
      <SelectField
        label="Category"
        value={category}
        options={CATEGORIES}
        onChange={setCategory}
      />
      <SelectField label="Unit" value={unit} options={UNITS} onChange={setUnit} />
      <TextField
        label="Opening quantity"
        value={quantity}
        onChangeText={setQuantity}
        keyboardType="decimal-pad"
        error={errors.quantity}
      />
      <TextField
        label="Min. level"
        value={minLevel}
        onChangeText={setMinLevel}
        keyboardType="decimal-pad"
      />
      <SelectField
        label="Location"
        value={location}
        options={LOCATIONS}
        onChange={setLocation}
      />
      <Button title="Save item" onPress={handleSave} loading={saving} />
    </Screen>
  );
}