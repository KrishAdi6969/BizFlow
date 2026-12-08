import { useCallback, useEffect, useMemo, useState } from 'react';
import { ActivityIndicator, ScrollView, StyleSheet, Text, View } from 'react-native';
import { Banner } from '../../components/Banner';
import { Button } from '../../components/Button';
import { Screen } from '../../components/Screen';
import { TextField } from '../../components/TextField';
import { useAuth } from '../../context/AuthContext';
import { useResponsive } from '../../hooks/useResponsive';
import {
  Auth,
  createCategory,
  fetchCategories,
  Option,
  SessionExpiredError,
} from '../../services/inventoryService';
import { cardRadius, colors, fontSize, shadows, spacing } from '../../theme';

const MAX_NAME_LENGTH = 100;

/** Lists the business's inventory categories and lets the user add new ones. */
export function Categories() {
  const { token, businessId, signOut } = useAuth();
  const { isTablet } = useResponsive();
  const auth: Auth | null = useMemo(
    () => (token && businessId ? { token, businessId: Number(businessId) } : null),
    [token, businessId],
  );

  const [categories, setCategories] = useState<Option[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');

  const [name, setName] = useState('');
  const [nameError, setNameError] = useState('');
  const [saveError, setSaveError] = useState('');
  const [added, setAdded] = useState('');
  const [saving, setSaving] = useState(false);

  const handleSessionError = useCallback(
    (e: unknown) => {
      if (e instanceof SessionExpiredError) signOut();
    },
    [signOut],
  );

  useEffect(() => {
    if (!auth) return;
    setLoading(true);
    fetchCategories(auth)
      .then(list => {
        setCategories(Array.isArray(list) ? list : []);
        setLoadError('');
      })
      .catch(e => {
        setLoadError(e.message);
        handleSessionError(e);
      })
      .finally(() => setLoading(false));
  }, [auth, handleSessionError]);

  const handleAdd = async () => {
    const trimmed = name.trim();
    setAdded('');
    setSaveError('');
    if (!trimmed) {
      setNameError('Category name is required');
      return;
    }
    if (trimmed.length > MAX_NAME_LENGTH) {
      setNameError(`Category name must be at most ${MAX_NAME_LENGTH} characters`);
      return;
    }
    if (categories.some(c => c.name.toLowerCase() === trimmed.toLowerCase())) {
      setNameError('A category with this name already exists');
      return;
    }
    if (!auth || saving) return;

    setNameError('');
    setSaving(true);
    try {
      const created = await createCategory(auth, trimmed);
      setCategories(list =>
        [...list, created].sort((a, b) => a.name.localeCompare(b.name)),
      );
      setName('');
      setAdded(`"${created.name}" added.`);
    } catch (e: unknown) {
      setSaveError(e instanceof Error ? e.message : 'Could not save the category.');
      handleSessionError(e);
    } finally {
      setSaving(false);
    }
  };

  const categoryItems = (
    <>
      {loadError ? <Banner message={loadError} variant="error" /> : null}
      {loading ? <ActivityIndicator color={colors.primary} style={styles.loader} /> : null}
      {!loading && !loadError && categories.length === 0 ? (
        <Text style={styles.empty}>No categories yet. Add your first one above.</Text>
      ) : null}
      {categories.map(c => (
        <View key={c.id} style={styles.row}>
          <Text style={styles.rowText} numberOfLines={1}>
            {c.name}
          </Text>
        </View>
      ))}
    </>
  );

  return (
    /* On tablets, pin the Add Category form on the left and scroll only the category list */
    <Screen title="Categories" scroll={!isTablet}>
      <View style={[styles.splitLayout, isTablet && styles.splitLayoutTablet]}>
        <View style={[styles.formCard, isTablet && styles.formPaneTablet]}>
          <TextField
            label="Category name"
            placeholder="e.g. Dry goods"
            value={name}
            onChangeText={text => {
              setName(text);
              setNameError('');
              setAdded('');
            }}
            autoCapitalize="words"
            maxLength={MAX_NAME_LENGTH}
            error={nameError}
            onSubmitEditing={handleAdd}
            returnKeyType="done"
          />
          {saveError ? <Banner message={saveError} variant="error" /> : null}
          {added ? <Banner message={added} variant="success" /> : null}
          <Button title="+ Add category" onPress={handleAdd} loading={saving} />
        </View>

        <View style={isTablet ? styles.listPaneTablet : undefined}>
          <Text style={[styles.heading, isTablet && styles.headingTablet]}>
            Your categories
          </Text>
          {isTablet ? (
            <ScrollView
              style={styles.listScroll}
              contentContainerStyle={styles.list}
              keyboardShouldPersistTaps="handled"
            >
              {categoryItems}
            </ScrollView>
          ) : (
            <View style={styles.list}>{categoryItems}</View>
          )}
        </View>
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  splitLayout: { gap: spacing.lg },
  splitLayoutTablet: { flex: 1, flexDirection: 'row', alignItems: 'stretch' },
  formPaneTablet: { width: 340, alignSelf: 'flex-start' },
  listPaneTablet: { flex: 1 },
  formCard: {
    width: '100%',
    backgroundColor: colors.white,
    borderWidth: 1,
    borderColor: colors.borderLight,
    borderRadius: cardRadius,
    padding: spacing.lg,
    ...shadows.card,
  },
  heading: {
    fontSize: fontSize.small,
    color: colors.muted,
    marginBottom: spacing.sm,
  },
  headingTablet: { marginTop: 0 },
  listScroll: { flex: 1 },
  list: { gap: spacing.sm, paddingBottom: spacing.sm },
  loader: { marginVertical: spacing.lg },
  empty: { color: colors.muted, textAlign: 'center', marginVertical: spacing.lg },
  row: {
    minHeight: 52,
    justifyContent: 'center',
    paddingHorizontal: spacing.md,
    borderWidth: 1,
    borderColor: colors.borderLight,
    borderRadius: cardRadius,
    backgroundColor: colors.white,
    ...shadows.card,
  },
  rowText: { fontSize: fontSize.button, fontWeight: '500', color: colors.text },
});
