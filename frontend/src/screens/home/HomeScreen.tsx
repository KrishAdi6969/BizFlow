import { ReactNode, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  ScrollView,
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
import { useAuth } from '../../context/AuthContext';
import { useAlerts } from '../../hooks/useAlerts';
import { useResponsive } from '../../hooks/useResponsive';
import { useAppNavigation } from '../../navigation/routes';
import { homeService } from '../../services/homeService';
import { colors, fontSize, spacing } from '../../theme';

type DashboardModuleId =
  | 'Inventory'
  | 'Analysis'
  | 'Audit'
  | 'Expenses'
  | 'Equipment'
  | 'AccessDenied';

type DashboardModule = {
  id: DashboardModuleId;
  title: string;
  testID: string;
  variant?: 'default' | 'danger' | 'muted';
  renderIcon: () => ReactNode;
};

const DASHBOARD_MODULES: DashboardModule[] = [
  {
    id: 'Inventory',
    title: 'Inventory',
    testID: 'inventory-module-card',
    renderIcon: () => <Package size={26} color={colors.primary} />,
  },
  {
    id: 'Analysis',
    title: 'Analysis',
    testID: 'analysis-module-card',
    renderIcon: () => <TrendingUp size={26} color={colors.primary} />,
  },
  {
    id: 'Audit',
    title: 'Audit',
    testID: 'audit-module-card',
    renderIcon: () => <ClipboardCheck size={26} color={colors.primary} />,
  },
  {
    id: 'Expenses',
    title: 'Expenses',
    testID: 'expenses-module-card',
    renderIcon: () => <CreditCard size={26} color={colors.primary} />,
  },
  {
    id: 'Equipment',
    title: 'Equipment',
    testID: 'equipment-module-card',
    renderIcon: () => <Wrench size={26} color={colors.primary} />,
  },
  {
    id: 'AccessDenied',
    title: 'Access Denied',
    testID: 'access-denied-module-card',
    variant: 'danger',
    renderIcon: () => <Lock size={26} color={colors.error} />,
  },
];

/**
 * Splits dashboard modules into evenly sized rows for the active breakpoint's
 * column count, avoiding brittle percentage-width math across phone and tablet.
 */
function chunkIntoRows<T>(items: T[], columns: number): T[][] {
  const rows: T[][] = [];
  for (let i = 0; i < items.length; i += columns) {
    rows.push(items.slice(i, i + columns));
  }
  return rows;
}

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
  const { isTablet, gridColumns, contentMaxWidth } = useResponsive();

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

  const handleCardPress = (moduleName: DashboardModuleId) => {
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

  const moduleRows = chunkIntoRows(DASHBOARD_MODULES, gridColumns);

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

      <ScrollView
        contentContainerStyle={styles.scrollContent}
        showsVerticalScrollIndicator={false}
      >
        {/* Center and cap the dashboard grid on tablets so cards remain balanced */}
        <View
          testID="home-content-container"
          style={[
            styles.content,
            isTablet && styles.centered,
            isTablet && { maxWidth: contentMaxWidth },
          ]}
        >
          <View style={styles.grid}>
            {moduleRows.map((row, rowIndex) => (
              <View
                key={`row-${rowIndex}`}
                testID="home-grid-row"
                style={styles.row}
              >
                {row.map(mod => (
                  <View key={mod.id} style={styles.cardWrapper}>
                    <ModuleCard
                      title={mod.title}
                      variant={mod.variant}
                      icon={mod.renderIcon()}
                      testID={mod.testID}
                      onPress={() => handleCardPress(mod.id)}
                    />
                  </View>
                ))}
                {/* Pad incomplete final rows with empty flex spacers to keep card widths uniform */}
                {row.length < gridColumns &&
                  Array.from({ length: gridColumns - row.length }).map((_, idx) => (
                    <View key={`spacer-${idx}`} style={styles.cardWrapper} />
                  ))}
              </View>
            ))}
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
      </ScrollView>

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
    backgroundColor: colors.background,
  },
  scrollContent: {
    flexGrow: 1,
    paddingBottom: spacing.xl,
  },
  content: {
    width: '100%',
    paddingHorizontal: spacing.xl,
    paddingTop: spacing.lg,
  },
  centered: {
    alignSelf: 'center',
  },
  grid: {
    gap: spacing.md,
  },
  row: {
    flexDirection: 'row',
    gap: spacing.md,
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
    fontSize: fontSize.body,
    color: colors.muted,
  },
  tapPrompt: {
    alignSelf: 'flex-start',
    fontSize: fontSize.small,
    color: colors.muted,
  },
});
