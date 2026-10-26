import { useEffect, useState } from 'react';
import { useIsFocused } from '@react-navigation/native';
import { useAuth } from '../context/AuthContext';

type Loader<T> = (signal: AbortSignal) => Promise<T>;
/** Reload on screen entry, account change, filter change, or explicit retry. */
export function useApiResource<T>(loader: Loader<T> | null) {
  const focused = useIsFocused();
  const { token, businessId } = useAuth();
  const [version, setVersion] = useState(0);
  const [state, setState] = useState<{
    loader: Loader<T> | null;
    data?: T;
    error?: string;
    loading: boolean;
  }>({ loader, loading: !!loader });
  useEffect(() => {
    if (!focused || !loader) {
      return;
    }
    const controller = new AbortController();
    setState({ loader, loading: true });
    if (!token || !businessId) {
      setState({
        loader,
        loading: false,
        error: 'Sign in with a business account to access this data.',
      });
      return () => controller.abort();
    }
    loader(controller.signal)
      .then(data => {
        if (!controller.signal.aborted) {
          setState({ loader, data, loading: false });
        }
      })
      .catch((error: Error) => {
        if (!controller.signal.aborted) {
          setState({ loader, loading: false, error: error.message });
        }
      });
    return () => controller.abort();
  }, [loader, focused, version, token, businessId]);
  return {
    data: state.loader === loader ? state.data : undefined,
    error: state.loader === loader ? state.error : undefined,
    loading: !!loader && (state.loader !== loader || state.loading),
    retry: () => setVersion(current => current + 1),
  };
}
