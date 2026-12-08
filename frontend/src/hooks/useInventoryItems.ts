import { useCallback, useEffect, useRef, useState } from 'react';
import { useFocusEffect } from '@react-navigation/native';
import { useAuth } from '../context/AuthContext';
import {
  fetchItems,
  InventoryRow,
  Option,
  SessionExpiredError,
} from '../services/inventoryService';

const SEARCH_DEBOUNCE_MS = 300;

export type InventoryFilters = {
  query: string;
  lowOnly: boolean;
  category: Option | null;
};

/**
 * Loads inventory rows for the given filters. Requests are debounced (so typing
 * in search does not fire one request per keystroke), stale responses are
 * ignored, the list reloads whenever the screen regains focus (e.g. after
 * Add / Edit / Detail), and an expired session signs the user out.
 */
export function useInventoryItems({ query, lowOnly, category }: InventoryFilters) {
  const { token, businessId, signOut } = useAuth();
  const [items, setItems] = useState<InventoryRow[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [refresh, setRefresh] = useState(0);
  const requestId = useRef(0);

  // Reload the list when coming back from Add / Edit / Detail
  useFocusEffect(
    useCallback(() => {
      setRefresh(r => r + 1);
    }, []),
  );

  // Load items whenever a filter changes (typing is debounced)
  useEffect(() => {
    if (!token || !businessId) return;
    const id = ++requestId.current;
    setLoading(true);

    const timer = setTimeout(() => {
      fetchItems(
        { token, businessId: Number(businessId) },
        { q: query.trim(), lowOnly, categoryId: category?.id ?? null },
      )
        .then(data => {
          if (id !== requestId.current) return; // a newer request exists
          setItems(Array.isArray(data) ? data : []);
          setError('');
        })
        .catch(e => {
          if (id !== requestId.current) return;
          setError(e.message);
          if (e instanceof SessionExpiredError) signOut();
        })
        .finally(() => {
          if (id === requestId.current) setLoading(false);
        });
    }, SEARCH_DEBOUNCE_MS);

    return () => clearTimeout(timer);
  }, [token, businessId, query, lowOnly, category, refresh, signOut]);

  return { items, loading, error };
}
