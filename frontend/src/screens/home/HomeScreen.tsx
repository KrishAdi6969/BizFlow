import { useEffect, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { HomeHeader, ModuleCard } from '../../components';
import { useAuth } from '../../context/AuthContext';
import { useAppNavigation } from '../../navigation/routes';
import { HomeSummary, homeService } from '../../services/homeService';
import { colors, spacing } from '../../theme';

type Props = {
  /** Automatically queries dashboard summary data on component mount. */
  autoFetch?: boolean;
  /** Initial loading state. */
  initialLoading?: boolean;
};

/**
 * Main dashboard view displaying quick-action module cards, header navigation,
 * and service loading status.
 */
export function HomeScreen({
  autoFetch = true,
  initialLoading = true,
}: Props) {
  const { signOut, user } = useAuth();
  const navigation = useAppNavigation();

  const [loading, setLoading] = useState(initialLoading);
  const [summary, setSummary] = useState<HomeSummary | null>(null);

  useEffect(() => {
    let isMounted = true;
    if (autoFetch) {
      setLoading(true);
      homeService
        .fetchSummary()
        .then(data => {
          if (isMounted) {
            setSummary(data);
          }
        })
        .catch(err => {
          if (isMounted) {
            setSummary({
              companyName: 'BizFlow',
              unreadAlertsCount: 0,
              activeModules: ['Inventory', 'Analysis', 'Audit', 'Expenses'],
            });
            console.warn('Failed to load home summary:', err);
          }
        })
        .finally(() => {
          if (isMounted) {
            setLoading(false);
          }
        });
    }
    return () => {
      isMounted = false;
    };
  }, [autoFetch]);

  const handleCardPress = (moduleName: string) => {
    if (moduleName === 'Expenses') {
      navigation.navigate('Expenses');
    } else if (moduleName === 'Inventory') {
      navigation.navigate('InventoryList');
    } else {
      Alert.alert(
        moduleName,
        `${moduleName} section will be connected as backend endpoints are wired.`,
      );
    }
  };

  const handleProfilePress = () => {
    Alert.alert(
      'Account',
      `Signed in as ${user?.fullName ?? user?.email ?? 'User'}`,
      [
        { text: 'Cancel', style: 'cancel' },
        { text: 'Sign Out', style: 'destructive', onPress: signOut },
      ],
    );
  };

  return (
    <SafeAreaView style={styles.safeArea}>
      <HomeHeader
        onPressProfile={handleProfilePress}
        onPressSettings={() =>
          Alert.alert(
            'Settings',
            'Settings screen will be connected in a future update.',
          )
        }
        onPressAlerts={() =>
          Alert.alert(
            'Alerts',
            'Alerts drawer will be connected in a future update.',
          )
        }
        hasUnreadAlerts={(summary?.unreadAlertsCount ?? 0) > 0}
      />

      <View style={styles.content}>
        <View style={styles.grid}>
          <View style={styles.row}>
            <View style={styles.cardWrapper}>
              <ModuleCard
                title="Inventory"
                testID="inventory-module-card"
                onPress={() => handleCardPress('Inventory')}
              />
            </View>
            <View style={styles.cardWrapper}>
              <ModuleCard
                title="Analysis"
                onPress={() => handleCardPress('Analysis')}
              />
            </View>
          </View>

          <View style={styles.row}>
            <View style={styles.cardWrapper}>
              <ModuleCard
                title="Audit"
                onPress={() => handleCardPress('Audit')}
              />
            </View>
            <View style={styles.cardWrapper}>
              <ModuleCard
                title="Expenses"
                testID="expenses-module-card"
                onPress={() => handleCardPress('Expenses')}
              />
            </View>
          </View>
        </View>

        <View style={styles.statusContainer}>
          {loading ? (
            <View
              testID="home-loading-indicator"
              style={styles.loadingContainer}
            >
              <ActivityIndicator size="small" color={colors.primary} />
              <Text style={styles.loadingText}>Loading...</Text>
            </View>
          ) : (
            <Text style={styles.tapPrompt}>
              Tap a card to open its section.
            </Text>
          )}
        </View>
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: {
    flex: 1,
    backgroundColor: colors.white,
  },
  content: {
    flex: 1,
    paddingHorizontal: spacing.xl,
    paddingTop: spacing.lg,
  },
  grid: {
    gap: 14,
  },
  row: {
    flexDirection: 'row',
    gap: 14,
  },
  cardWrapper: {
    flex: 1,
  },
  statusContainer: {
    marginTop: spacing.xl,
    alignItems: 'center',
    minHeight: 40,
    justifyContent: 'center',
  },
  loadingContainer: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.sm,
  },
  loadingText: {
    fontSize: 14,
    color: colors.muted,
  },
  tapPrompt: {
    alignSelf: 'flex-start',
    fontSize: 12,
    color: colors.muted,
  },
});
