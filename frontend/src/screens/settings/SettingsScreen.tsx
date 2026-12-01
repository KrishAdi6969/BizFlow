import { Alert, StyleSheet, Text, View } from 'react-native';
import { ListOption, Screen } from '../../components';
import { useAuth } from '../../context/AuthContext';
import { useAppNavigation } from '../../navigation/routes';
import { colors, spacing } from '../../theme';

/**
 * Application settings and account management screen.
 */
export function SettingsScreen() {
  const { signOut } = useAuth();
  const navigation = useAppNavigation();

  return (
    <Screen title="Settings">
      <View style={styles.list}>
        <ListOption
          title="Account details"
          onPress={() => navigation.navigate('Profile')}
        />

        <ListOption
          title="Notification history"
          onPress={() => navigation.navigate('NotificationHistory')}
        />

        <ListOption
          title="Log out"
          variant="danger"
          onPress={signOut}
        />
      </View>

      <Text style={styles.footerNote}>
        Account destinations will connect as backend endpoints are wired.
      </Text>
    </Screen>
  );
}

const styles = StyleSheet.create({
  list: {
    marginTop: spacing.sm,
  },
  footerNote: {
    fontSize: 12,
    color: colors.muted,
    textAlign: 'center',
    marginTop: spacing.xl,
  },
});
