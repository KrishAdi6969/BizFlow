import { useCallback, useEffect, useRef, useState } from 'react';
import { FlatList, Pressable, StyleSheet, Text, View } from 'react-native';
import { colors, spacing } from '../theme';
import { Button } from './Button';
import { ListOption } from './ListOption';
import { PickerModal, pickerStyles } from './PickerModal';
import { SearchField } from './SearchField';

export type SearchOption = { label: string; value: string };

export type SearchPage = { options: SearchOption[]; hasMore: boolean };

type Props = {
  label: string;
  /** What the closed field shows, e.g. the selected item's name. */
  valueLabel: string;
  /**
   * Loads one page of matches from the server. Called with page 0 when the picker opens or the search
   * changes, then page 1, 2... as the list is scrolled to the end.
   */
  loadPage: (query: string, page: number, signal: AbortSignal) => Promise<SearchPage>;
  onChange: (option: SearchOption) => void;
  /** Shown above the results while the search box is empty, e.g. "All items". */
  pinnedOptions?: SearchOption[];
  placeholder?: string;
  emptyText?: string;
  /** Wait this long after typing stops before searching. @default 300 */
  debounceMs?: number;
};

type Results = {
  options: SearchOption[];
  page: number;
  hasMore: boolean;
  loading: boolean;
  error?: string;
};

const START: Results = { options: [], page: -1, hasMore: true, loading: false };

/**
 * A select field whose options come from a server-side search, for lists too long to send to the
 * phone in one go (e.g. a business with thousands of inventory items). Looks like `SelectField`
 * when closed; opens a dialog with a search box and a list that loads more as you scroll.
 *
 * Example usage:
 * ```tsx
 * <SearchSelectField
 *   label="Item"
 *   valueLabel={selected.label}
 *   pinnedOptions={[{ label: 'All items', value: 'all' }]}
 *   loadPage={(q, page, signal) => api.search(q, page, signal)}
 *   onChange={setSelected}
 * />
 * ```
 */
export function SearchSelectField({
  label,
  valueLabel,
  loadPage,
  onChange,
  pinnedOptions = [],
  placeholder = 'Search...',
  emptyText = 'No matches.',
  debounceMs = 300,
}: Props) {
  const [open, setOpen] = useState(false);
  const [query, setQuery] = useState('');
  const [results, setResults] = useState<Results>(START);
  const request = useRef<AbortController | null>(null);

  const fetchPage = useCallback(
    (term: string, page: number) => {
      request.current?.abort();
      const controller = new AbortController();
      request.current = controller;
      setResults(current => ({ ...(page === 0 ? START : current), loading: true, error: undefined }));
      loadPage(term, page, controller.signal)
        .then(result => {
          if (controller.signal.aborted) return;
          setResults(current => ({
            options: page === 0 ? result.options : [...current.options, ...result.options],
            page,
            hasMore: result.hasMore,
            loading: false,
          }));
        })
        .catch((error: Error) => {
          if (controller.signal.aborted) return;
          setResults(current => ({ ...current, loading: false, error: error.message }));
        });
    },
    [loadPage],
  );

  // First page when the dialog opens, and again (after a pause) whenever the search changes
  useEffect(() => {
    if (!open) return;
    const timer = setTimeout(() => fetchPage(query, 0), query ? debounceMs : 0);
    return () => clearTimeout(timer);
  }, [open, query, debounceMs, fetchPage]);

  // Stop any request in flight when the dialog closes or the field unmounts
  useEffect(() => {
    if (!open) request.current?.abort();
  }, [open]);
  useEffect(() => () => request.current?.abort(), []);

  const loadMore = () => {
    if (results.loading || !results.hasMore || results.error || results.page < 0) return;
    fetchPage(query, results.page + 1);
  };

  const close = () => {
    setOpen(false);
    setQuery('');
    setResults(START);
  };

  const choose = (option: SearchOption) => {
    onChange(option);
    close();
  };

  const listed = query.trim() ? results.options : [...pinnedOptions, ...results.options];

  return (
    <View style={pickerStyles.container}>
      <Text style={pickerStyles.label}>{label}</Text>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={label}
        accessibilityValue={{ text: valueLabel }}
        onPress={() => setOpen(true)}
        style={pickerStyles.field}
      >
        <Text style={pickerStyles.value} numberOfLines={1}>
          {valueLabel}
        </Text>
        <Text style={pickerStyles.label}>⌄</Text>
      </Pressable>
      <PickerModal
        visible={open}
        title={label}
        onClose={close}
        dialogStyle={styles.dialogHeight}
      >
        <SearchField
          value={query}
          onChangeText={setQuery}
          placeholder={placeholder}
          autoFocus
          autoCorrect={false}
        />
        <FlatList
          data={listed}
          keyExtractor={option => option.value}
          renderItem={({ item: option }) => (
            <ListOption title={option.label} onPress={() => choose(option)} />
          )}
          onEndReached={loadMore}
          onEndReachedThreshold={0.5}
          keyboardShouldPersistTaps="handled"
          style={styles.list}
          ListEmptyComponent={
            !results.loading && !results.error && results.page >= 0 ? (
              <Text style={styles.status}>{emptyText}</Text>
            ) : undefined
          }
          ListFooterComponent={
            results.loading ? (
              <Text style={styles.status}>Loading...</Text>
            ) : results.error ? (
              <View>
                <Text style={[styles.status, styles.error]}>{results.error}</Text>
                <Button
                  title="Retry"
                  variant="outline"
                  onPress={() => fetchPage(query, Math.max(0, results.page + 1))}
                />
              </View>
            ) : undefined
          }
        />
      </PickerModal>
    </View>
  );
}

const styles = StyleSheet.create({
  dialogHeight: { height: '80%' },
  list: { flex: 1, marginBottom: spacing.md },
  status: { color: colors.muted, textAlign: 'center', marginVertical: spacing.md },
  error: { color: colors.error },
});
