import { useEffect, useState } from 'react';
import {
  ActivityIndicator,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import {
  ClipboardCheck,
  CreditCard,
  Lock,
  Package,
  TrendingUp,
  Wrench,
} from 'lucide-react-native';
import { AlertsPanel } from '../../components/AlertsPanel';
import { HomeHeader } from '../../components/HomeHeader';
import { ModuleCard } from '../../components/ModuleCard';
import { useAlerts } from '../../hooks/useAlerts';
import { useAppNavigation } from '../../navigation/routes';
import { useAuth } from '../../context/AuthContext';
import { homeService } from '../../services/homeService';
import { colors, spacing } from '../../theme';

type Props = {
  /** Automatically queries dashboard summary and unread alert count on mount. */
  autoFetch?: boolean;
  /** Initial loading state. */
  initialLoading?: boolean;
};

/**
 * Main dashboard view displaying quick-action module cards, header navigation,
 * live application alerts, and service loading status.
 */
export function HomeScreen({
  autoFetch = true,
  initialLoading = true,
}: Props) {
  const navigation = useAppNavigation();
  const { user } = useAuth();

  const [loading, setLoading] = useState(initialLoading);
  const [showAlerts, setShowAlerts] = useState(false);

  const {
    alerts,
    unreadCount,
    loading: alertsLoading,
    error: alertsError,
    refreshUnreadCount,
    loadAlerts,
    markAsRead,
    markAllAsRead,
  } = useAlerts(autoFetch);

  useEffect(() => {
    let isMounted = true;
    if (autoFetch) {
      setLoading(true);
      homeService
        .fetchSummary()
        .catch(err => {
          console.warn('Failed to load home summary:', err);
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

  // Refresh the bell badge whenever the user returns to Home (e.g. after removing stock).
  useEffect(() => {
    if (!autoFetch || typeof navigation.addListener !== 'function') {
      return;
    }
    return navigation.addListener('focus', () => {
      refreshUnreadCount();
    });
  }, [autoFetch, navigation, refreshUnreadCount]);

  const handleOpenAlerts = () => {
    setShowAlerts(true);
    loadAlerts();
  };

  const handleCardPress = (moduleName: string) => {
    if (moduleName === 'Expenses') {
      navigation.navigate('Expenses');
    } else if (moduleName === 'Inventory') {
      navigation.navigate('InventoryList');
    } else if (moduleName === 'Analysis') {
      navigation.navigate('Analysis');
    } else if (moduleName === 'Audit') {
      navigation.navigate('Audit');
    } else if (moduleName === 'Equipment') {
      navigation.navigate('Equipment');
    } else if (moduleName === 'AccessDenied') {
      navigation.navigate('Expenses', { previewDenied: true });
    }
  };

  return (
    <SafeAreaView style={styles.safeArea}>
      <HomeHeader
        onPressProfile={() => navigation.navigate('Profile')}
        onPressSettings={() => navigation.navigate('Settings')}
        onPressAlerts={handleOpenAlerts}
        hasUnreadAlerts={unreadCount > 0}
        avatarUrl={user?.avatarUrl}
        avatarInitial={user?.fullName ? user.fullName.trim().charAt(0).toUpperCase() : undefined}
      />

      <View style={styles.content}>
        <View style={styles.grid}>
          <View style={styles.row}>
            <View style={styles.cardWrapper}>
              <ModuleCard
                title="Inventory"
                icon={<Package size={28} color={colors.primary} />}
                testID="inventory-module-card"
                onPress={() => handleCardPress('Inventory')}
              />
            </View>
            <View style={styles.cardWrapper}>
              <ModuleCard
                title="Analysis"
                icon={<TrendingUp size={28} color={colors.primary} />}
                testID="analysis-module-card"
                onPress={() => handleCardPress('Analysis')}
              />
            </View>
          </View>

          <View style={styles.row}>
            <View style={styles.cardWrapper}>
              <ModuleCard
                title="Audit"
                icon={<ClipboardCheck size={28} color={colors.primary} />}
                testID="audit-module-card"
                onPress={() => handleCardPress('Audit')}
              />
            </View>
            <View style={styles.cardWrapper}>
              <ModuleCard
                title="Expenses"
                icon={<CreditCard size={28} color={colors.primary} />}
                testID="expenses-module-card"
                onPress={() => handleCardPress('Expenses')}
              />
            </View>
          </View>

          <View style={styles.row}>
            <View style={styles.cardWrapper}>
              <ModuleCard
                title="Equipment"
                icon={<Wrench size={28} color={colors.primary} />}
                testID="equipment-module-card"
                onPress={() => handleCardPress('Equipment')}
              />
            </View>
            <View style={styles.cardWrapper}>
              <ModuleCard
                title="Access Denied"
                variant="danger"
                icon={<Lock size={28} color={colors.error} />}
                testID="access-denied-module-card"
                onPress={() => handleCardPress('AccessDenied')}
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

      <AlertsPanel
        visible={showAlerts}
        onClose={() => setShowAlerts(false)}
        alerts={alerts}
        loading={alertsLoading}
        error={alertsError}
        onRetry={loadAlerts}
        onMarkRead={markAsRead}
        onMarkAllRead={markAllAsRead}
        onViewHistory={() => {
          setShowAlerts(false);
          navigation.navigate('NotificationHistory');
        }}
      />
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
