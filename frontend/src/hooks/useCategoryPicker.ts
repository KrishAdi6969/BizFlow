import { useState } from 'react';
import { useAuth } from '../context/AuthContext';
import {
  fetchCategories,
  Option,
  SessionExpiredError,
} from '../services/inventoryService';

/**
 * State for a category picker modal. Opening it always fetches fresh
 * categories from the backend so newly created categories show up; an expired
 * session signs the user out.
 */
export function useCategoryPicker() {
  const { token, businessId, signOut } = useAuth();
  const [categories, setCategories] = useState<Option[]>([]);
  const [open, setOpen] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const openPicker = () => {
    setOpen(true);
    if (!token || !businessId) return;

    setLoading(true);
    setError('');

    fetchCategories({ token, businessId: Number(businessId) })
      .then(list => setCategories(Array.isArray(list) ? list : []))
      .catch(e => {
        setError(e.message);
        if (e instanceof SessionExpiredError) signOut();
      })
      .finally(() => setLoading(false));
  };

  const closePicker = () => setOpen(false);

  return { categories, open, loading, error, openPicker, closePicker };
}
