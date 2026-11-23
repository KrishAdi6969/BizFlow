import { useEffect, useRef } from 'react';
import {
  ActivityIndicator,
  Animated,
  Dimensions,
  Modal,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { colors, radius, spacing } from '../theme';
import { formatAlertTimestamp } from '../utils/alertFormat';

export type AlertItem = {
  id: string;
  title: string;
  message?: string;
  type?: 'critical' | 'warning' | 'info';
  createdAt?: string;
  read?: boolean;
};

type Props = {
  /** Controls visibility of the slide-in alerts drawer. */
  visible: boolean;
  /** Callback fired when user closes the panel via the close button or backdrop. */
  onClose: () => void;
  /** List of alerts to display in the drawer, newest first. */
  alerts?: AlertItem[];
  /** True while alerts are being loaded from the backend. */
  loading?: boolean;
  /** Optional error message shown when loading alerts fails. */
  error?: string | null;
  /** Callback fired when user taps Retry after a load error. */
  onRetry?: () => void;
  /** Callback fired when user manually dismisses a single unread alert. */
  onMarkRead?: (id: string) => void;
  /** Callback fired when user manually marks all unread alerts as read. */
  onMarkAllRead?: () => void;
};

const SCREEN_WIDTH = Dimensions.get('window').width;
const PANEL_WIDTH = Math.min(SCREEN_WIDTH * 0.82, 320);

/**
 * Slide-in notification drawer that animates from the right side of the screen
 * with a synchronized backdrop fade and per-alert manual dismissal controls.
 */
export function AlertsPanel({
  visible,
  onClose,
  alerts = [],
  loading = false,
  error = null,
  onRetry,
  onMarkRead,
  onMarkAllRead,
}: Props) {
  const slideAnim = useRef(new Animated.Value(PANEL_WIDTH)).current;
  const isClosing = useRef(false);

  // Synchronize backdrop opacity with drawer slide translation
  const backdropOpacity = slideAnim.interpolate({
    inputRange: [0, PANEL_WIDTH],
    outputRange: [1, 0],
    extrapolate: 'clamp',
  });

  useEffect(() => {
    if (visible) {
      isClosing.current = false;
      slideAnim.setValue(PANEL_WIDTH);
      Animated.timing(slideAnim, {
        toValue: 0,
        duration: 250,
        useNativeDriver: true,
      }).start();
    }
  }, [visible, slideAnim]);

  const handleClose = () => {
    if (isClosing.current) {
      return;
    }
    isClosing.current = true;

    Animated.timing(slideAnim, {
      toValue: PANEL_WIDTH,
      duration: 200,
      useNativeDriver: true,
    }).start(() => {
      isClosing.current = false;
      onClose();
    });
  };

  if (!visible) {
    return null;
  }

  const hasUnread = alerts.some(item => item.read === false);

  return (
    <Modal
      transparent
      visible={visible}
      animationType="none"
      onRequestClose={handleClose}
    >
      <View style={styles.container}>
        <Animated.View
          style={[
            styles.backdrop,
            {
              opacity: backdropOpacity,
            },
          ]}
        >
          <Pressable
            testID="alerts-backdrop-pressable"
            style={StyleSheet.absoluteFill}
            accessibilityRole="button"
            accessibilityLabel="Dismiss alerts panel"
            onPress={handleClose}
          />
        </Animated.View>

        <Animated.View
          style={[
            styles.panel,
            {
              transform: [{ translateX: slideAnim }],
            },
          ]}
        >
          <View style={styles.header}>
            <Text style={styles.title}>Alerts</Text>
            <View style={styles.headerActions}>
              {hasUnread && onMarkAllRead && (
                <Pressable
                  testID="mark-all-alerts-read"
                  accessibilityRole="button"
                  accessibilityLabel="Mark all alerts as read"
                  onPress={onMarkAllRead}
                  style={styles.markAllButton}
                >
                  <Text style={styles.markAllText}>Mark all read</Text>
                </Pressable>
              )}
              <Pressable
                accessibilityRole="button"
                accessibilityLabel="Close alerts"
                onPress={handleClose}
                hitSlop={spacing.md}
                style={styles.closeButton}
              >
                <Text style={styles.closeText}>✕</Text>
              </Pressable>
            </View>
          </View>

          <View style={styles.divider} />

          <ScrollView
            contentContainerStyle={styles.content}
            showsVerticalScrollIndicator={false}
          >
            {loading ? (
              <ActivityIndicator
                color={colors.primary}
                style={styles.centeredState}
              />
            ) : error ? (
              <View style={styles.centeredState}>
                <Text style={styles.errorText}>{error}</Text>
                {onRetry && (
                  <Pressable
                    testID="alerts-retry-button"
                    accessibilityRole="button"
                    onPress={onRetry}
                    style={styles.retryButton}
                  >
                    <Text style={styles.retryText}>Retry</Text>
                  </Pressable>
                )}
              </View>
            ) : alerts.length > 0 ? (
              alerts.map(item => (
                <AlertCard
                  key={item.id}
                  item={item}
                  onMarkRead={onMarkRead}
                />
              ))
            ) : (
              <Text style={styles.emptyText}>No alerts right now.</Text>
            )}
          </ScrollView>
        </Animated.View>
      </View>
    </Modal>
  );
}

/** Renders a single alert card with severity colors, timestamp, and optional dismiss action. */
function AlertCard({
  item,
  onMarkRead,
}: {
  item: AlertItem;
  onMarkRead?: (id: string) => void;
}) {
  const isCritical = item.type === 'critical';
  const isWarning = item.type === 'warning';
  const isUnread = item.read === false;
  const formattedTime = item.createdAt
    ? formatAlertTimestamp(item.createdAt)
    : '';

  return (
    <View
      style={[
        styles.alertCard,
        isCritical
          ? styles.criticalCard
          : isWarning
            ? styles.warningCard
            : styles.infoCard,
        // Keep read alerts visible as history, but visually softer than unread alerts.
        !isUnread && item.read === true && styles.readCard,
      ]}
    >
      <View style={styles.cardHeader}>
        <Text
          style={[
            styles.alertText,
            isCritical
              ? styles.criticalText
              : isWarning
                ? styles.warningText
                : styles.infoText,
          ]}
        >
          {item.title}
        </Text>
        {isUnread && <View style={styles.cardUnreadDot} />}
      </View>

      {item.message ? (
        <Text style={styles.alertSubtext}>{item.message}</Text>
      ) : null}

      <View style={styles.cardFooter}>
        {formattedTime ? (
          <Text style={styles.timestampText}>{formattedTime}</Text>
        ) : (
          <View />
        )}
        {isUnread && onMarkRead && (
          <Pressable
            testID={`dismiss-alert-${item.id}`}
            accessibilityRole="button"
            accessibilityLabel={`Mark ${item.title} as read`}
            onPress={() => onMarkRead(item.id)}
            hitSlop={spacing.xs}
          >
            <Text style={styles.dismissText}>Mark read</Text>
          </Pressable>
        )}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
  },
  backdrop: {
    ...StyleSheet.absoluteFill,
    backgroundColor: 'rgba(17, 24, 39, 0.4)',
  },
  panel: {
    position: 'absolute',
    top: 0,
    right: 0,
    bottom: 0,
    width: PANEL_WIDTH,
    backgroundColor: colors.white,
    paddingTop: 54,
    shadowColor: '#000',
    shadowOffset: { width: -2, height: 0 },
    shadowOpacity: 0.15,
    shadowRadius: 8,
    elevation: 8,
  },
  header: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: spacing.lg,
    paddingBottom: spacing.md,
  },
  headerActions: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.sm,
  },
  title: {
    fontSize: 18,
    fontWeight: '600',
    color: colors.text,
  },
  markAllButton: {
    paddingVertical: spacing.xs,
    paddingHorizontal: spacing.sm,
  },
  markAllText: {
    fontSize: 12,
    fontWeight: '600',
    color: colors.primary,
  },
  closeButton: {
    padding: spacing.xs,
  },
  closeText: {
    fontSize: 16,
    fontWeight: '500',
    color: colors.muted,
  },
  divider: {
    height: 1,
    backgroundColor: colors.border,
  },
  content: {
    padding: spacing.lg,
    gap: spacing.sm,
  },
  alertCard: {
    padding: spacing.md,
    borderRadius: radius,
    minHeight: 44,
    justifyContent: 'center',
  },
  criticalCard: {
    backgroundColor: '#fee2e2',
  },
  warningCard: {
    backgroundColor: '#fef3c7',
  },
  infoCard: {
    backgroundColor: colors.inputBackground,
  },
  readCard: {
    opacity: 0.72,
  },
  cardHeader: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: spacing.xs,
  },
  cardUnreadDot: {
    width: 7,
    height: 7,
    borderRadius: 4,
    backgroundColor: colors.primary,
  },
  alertText: {
    flex: 1,
    fontSize: 13,
    fontWeight: '600',
  },
  criticalText: {
    color: '#b91c1c',
  },
  warningText: {
    color: '#d97706',
  },
  infoText: {
    color: colors.text,
  },
  alertSubtext: {
    fontSize: 12,
    color: colors.muted,
    marginTop: 3,
  },
  cardFooter: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    marginTop: spacing.xs,
  },
  timestampText: {
    fontSize: 11,
    color: colors.muted,
  },
  dismissText: {
    fontSize: 11,
    fontWeight: '600',
    color: colors.primary,
  },
  centeredState: {
    alignItems: 'center',
    marginTop: spacing.xl,
    gap: spacing.sm,
  },
  errorText: {
    fontSize: 13,
    color: '#b91c1c',
    textAlign: 'center',
  },
  retryButton: {
    paddingVertical: spacing.xs,
    paddingHorizontal: spacing.md,
    borderRadius: radius,
    borderWidth: 1,
    borderColor: colors.border,
  },
  retryText: {
    fontSize: 12,
    fontWeight: '600',
    color: colors.text,
  },
  emptyText: {
    fontSize: 13,
    color: colors.muted,
    textAlign: 'center',
    marginTop: spacing.xl,
  },
});
