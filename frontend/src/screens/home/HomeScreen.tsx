import { StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { Button } from '../../components';
import { useAuth } from '../../context/AuthContext';
import { useAppNavigation } from '../../navigation/routes';
import { colors, fontSize, spacing } from '../../theme';

/**
 * HomeScreen - Blank Placeholder
 *
 * Blank placeholder screen awaiting the official Figma home design specification.
 * Provides a Sign Out action to allow testing authentication and navigation transitions.
 */
export function HomeScreen() {
  const { signOut } = useAuth();
  const navigation = useAppNavigation();

  return (
    <SafeAreaView style={styles.container}>
      <View style={styles.placeholderBox}>
        <Text style={styles.title}>Home Screen</Text>
        <Text style={styles.subtitle}>
          Blank placeholder — home design specification will be provided later.
        </Text>
      </View>

      <View style={styles.footer}>
        <Button
          title="Equipment"
          onPress={() => navigation.navigate('Equipment')}
        />
        <View style={styles.buttonGap} />
        <Button
          title="Expenses"
          onPress={() => navigation.navigate('Expenses')}
        />
        <View style={styles.buttonGap} />
        {/* Temporary: previews the access denied screen until login returns real roles. */}
        <Button
          title="Expenses (access denied preview)"
          variant="outline"
          onPress={() =>
            navigation.navigate('Expenses', { previewDenied: true })
          }
        />
        <View style={styles.buttonGap} />

                <Button
          title="Inventory"
          onPress={() => navigation.navigate('InventoryList')}
        />
      </View>

      <View style={styles.footer}>
        <Button title="Sign Out" variant="outline" onPress={signOut} />
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  buttonGap: { height: spacing.md },
  container: {
    flex: 1,
    backgroundColor: colors.white,
    padding: spacing.xl,
    justifyContent: 'space-between',
  },
  placeholderBox: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: spacing.lg,
  },
  title: {
    fontSize: fontSize.title,
    fontWeight: '700',
    color: colors.text,
    marginBottom: spacing.sm,
  },
  subtitle: {
    fontSize: fontSize.body,
    color: colors.muted,
    textAlign: 'center',
    lineHeight: 20,
  },
  footer: {
    paddingTop: spacing.md,
  },
});
