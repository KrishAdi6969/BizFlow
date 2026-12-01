import { useEffect, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { fetchCategories, Option } from '../services/inventoryService';

/**
 * Loads the business's inventory categories once for use as optional filter
 * chips. Failures are swallowed and yield an empty list, so a screen stays
 * usable when categories cannot be fetched.
 */
export function useCategoryOptions(): Option[] {
  const { token, businessId } = useAuth();
  const [categories, setCategories] = useState<Option[]>([]);

  useEffect(() => {
    if (!token || !businessId) {
      return;
    }
    fetchCategories({ token, businessId: Number(businessId) })
      .then(list => setCategories(Array.isArray(list) ? list : []))
      .catch(() => {
        // Category chips are optional; keep the screen usable even if they fail.
      });
  }, [token, businessId]);

  return categories;
}
