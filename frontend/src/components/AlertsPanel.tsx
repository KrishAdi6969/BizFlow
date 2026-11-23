import { useEffect, useRef } from 'react';
import {
  ActivityIndicator,
  Animated,
  Modal,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { colors, spacing } from '../theme';
import { AlertCard } from './alerts/AlertCard';
import { PANEL_WIDTH, styles } from './alerts/AlertsPanel.styles';
import type { AlertItem } from '../types/alert';
import { useResponsive } from '../hooks/useResponsive';
import { colors, fontSize, radius, spacing } from '../theme';
import { formatAlertTimestamp } from '../utils/alertFormat';

export type { AlertItem } from '../types/alert';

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
  /** Callback fired when user taps the link to view full notification history in Settings. */
  onViewHistory?: () => void;
};

/**
 * Slide-in notification drawer that animates from the right side of the screen
 * with a synchronized backdrop fade and separate New vs. Earlier alert sections.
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
  onViewHistory,
}: Props) {
  // Compute drawer width reactively so rotation and tablet screens never use stale launch dimensions.
  const { width, isTablet } = useResponsive();
  const panelWidth = isTablet
    ? Math.min(width * 0.45, 380)
    : Math.min(width * 0.82, 320);

  const slideAnim = useRef(new Animated.Value(panelWidth)).current;
  const isClosing = useRef(false);

  // Synchronize backdrop opacity with drawer slide translation
  const backdropOpacity = slideAnim.interpolate({
    inputRange: [0, panelWidth],
    outputRange: [1, 0],
    extrapolate: 'clamp',
  });

  useEffect(() => {
    if (visible) {
      isClosing.current = false;
      slideAnim.setValue(panelWidth);
      Animated.timing(slideAnim, {
        toValue: 0,
        duration: 250,
        useNativeDriver: true,
      }).start();
    }
  }, [visible, slideAnim, panelWidth]);

  const handleClose = () => {
    if (isClosing.current) {
      return;
    }
    isClosing.current = true;

    Animated.timing(slideAnim, {
      toValue: panelWidth,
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

  // Split alerts into active (unread) and historical (read) while preserving
  // each group's newest-first ordering from the backend.
  const unreadAlerts = alerts.filter(item => item.read !== true);
  const readAlerts = alerts.filter(item => item.read === true);
  const hasUnread = unreadAlerts.length > 0;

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
              width: panelWidth,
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
              <>
                {unreadAlerts.length > 0 && (
                  <View testID="alerts-section-new" style={styles.section}>
                    <View style={styles.sectionHeader}>
                      <Text style={styles.sectionTitle}>NEW</Text>
                      <View style={styles.sectionBadge}>
                        <Text style={styles.sectionBadgeText}>
                          {unreadAlerts.length}
                        </Text>
                      </View>
                    </View>
                    {unreadAlerts.map(item => (
                      <AlertCard
                        key={item.id}
                        item={item}
                        onMarkRead={onMarkRead}
                      />
                    ))}
                  </View>
                )}

                {unreadAlerts.length > 0 && readAlerts.length > 0 && (
                  <View style={styles.sectionDivider} />
                )}

                {readAlerts.length > 0 && (
                  <View testID="alerts-section-earlier" style={styles.section}>
                    <View style={styles.sectionHeader}>
                      <Text style={styles.sectionTitleMuted}>EARLIER</Text>
                    </View>
                    {readAlerts.map(item => (
                      <AlertCard
                        key={item.id}
                        item={item}
                        onMarkRead={onMarkRead}
                      />
                    ))}
                  </View>
                )}
              </>
            ) : (
              <Text style={styles.emptyText}>No recent alerts right now.</Text>
            )}
          </ScrollView>

          {onViewHistory && (
            <View style={styles.drawerFooter}>
              <Pressable
                testID="alerts-view-history"
                accessibilityRole="button"
                onPress={onViewHistory}
                style={styles.historyButton}
              >
                <Text style={styles.historyButtonText}>
                  View older notifications
                </Text>
              </Pressable>
            </View>
          )}
        </Animated.View>
      </View>
    </Modal>
  );
}

/**
 * Renders a single alert card. Unread cards use vivid severity backgrounds and
 * a left accent bar; read cards use a neutral muted surface so history stays
 * clearly distinct from active notifications.
 */
function AlertCard({
  item,
  onMarkRead,
}: {
  item: AlertItem;
  onMarkRead?: (id: string) => void;
}) {
  const isCritical = item.type === 'critical';
  const isWarning = item.type === 'warning';
  const isRead = item.read === true;
  const isUnread = item.read === false;
  const formattedTime = item.createdAt
    ? formatAlertTimestamp(item.createdAt)
    : '';

  const cardSurfaceStyle = isRead
    ? styles.readCard
    : isCritical
      ? styles.criticalCard
      : isWarning
        ? styles.warningCard
        : styles.infoCard;

  const titleStyle = isRead
    ? styles.readTitleText
    : isCritical
      ? styles.criticalText
      : isWarning
        ? styles.warningText
        : styles.infoText;

  return (
    <View style={[styles.alertCard, cardSurfaceStyle]}>
      <View style={styles.cardHeader}>
        <Text style={[styles.alertText, titleStyle]}>{item.title}</Text>
        {isUnread && <View style={styles.cardUnreadDot} />}
      </View>

      {item.message ? (
        <Text
          style={[styles.alertSubtext, isRead && styles.readSubtext]}
        >
          {item.message}
        </Text>
      ) : null}

      <View style={styles.cardFooter}>
        <View style={styles.metaRow}>
          {item.category ? (
            <Text style={[styles.categoryTag, isRead && styles.readCategoryTag]}>
              {item.category}
            </Text>
          ) : null}
          {formattedTime ? (
            <Text style={styles.timestampText}>{formattedTime}</Text>
          ) : null}
        </View>
        {isUnread && onMarkRead ? (
          <Pressable
            testID={`dismiss-alert-${item.id}`}
            accessibilityRole="button"
            accessibilityLabel={`Mark ${item.title} as read`}
            onPress={() => onMarkRead(item.id)}
            hitSlop={spacing.xs}
          >
            <Text style={styles.dismissText}>Mark read</Text>
          </Pressable>
        ) : isRead ? (
          <Text style={styles.readLabel}>Read</Text>
        ) : null}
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
    fontSize: fontSize.title,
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
    fontSize: fontSize.button,
    fontWeight: '500',
    color: colors.muted,
  },
  divider: {
    height: 1,
    backgroundColor: colors.borderLight,
  },
  content: {
    padding: spacing.lg,
    gap: spacing.md,
  },
  section: {
    gap: spacing.sm,
  },
  sectionHeader: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.xs,
    marginBottom: 2,
  },
  sectionTitle: {
    fontSize: 11,
    fontWeight: '700',
    letterSpacing: 0.8,
    color: colors.text,
  },
  sectionTitleMuted: {
    fontSize: 11,
    fontWeight: '700',
    letterSpacing: 0.8,
    color: colors.muted,
  },
  sectionBadge: {
    backgroundColor: colors.primary,
    borderRadius: 10,
    paddingHorizontal: 6,
    paddingVertical: 1,
  },
  sectionBadgeText: {
    fontSize: 10,
    fontWeight: '700',
    color: colors.white,
  },
  sectionDivider: {
    height: 1,
    backgroundColor: colors.border,
    marginVertical: spacing.xs,
  },
  alertCard: {
    padding: spacing.md,
    borderRadius: radius,
    minHeight: 44,
    justifyContent: 'center',
  },
  criticalCard: {
    backgroundColor: '#fee2e2',
    borderLeftWidth: 3,
    borderLeftColor: '#dc2626',
  },
  warningCard: {
    backgroundColor: colors.warningLight,
    borderLeftWidth: 3,
    borderLeftColor: colors.warning,
  },
  infoCard: {
    backgroundColor: '#e6f4f1',
    borderLeftWidth: 3,
    borderLeftColor: colors.primary,
  },
  readCard: {
    backgroundColor: '#f9fafb',
    borderWidth: 1,
    borderColor: colors.border,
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
    fontSize: fontSize.body,
    fontWeight: '600',
  },
  criticalText: {
    color: '#991b1b',
  },
  warningText: {
    color: '#b45309',
  },
  infoText: {
    color: colors.text,
  },
  readTitleText: {
    color: colors.muted,
    fontWeight: '500',
  },
  alertSubtext: {
    fontSize: fontSize.small,
    color: '#4b5563',
    marginTop: 3,
  },
  readSubtext: {
    color: '#9ca3af',
  },
  cardFooter: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    marginTop: spacing.xs,
  },
  metaRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.xs,
  },
  categoryTag: {
    fontSize: 10,
    fontWeight: '600',
    color: colors.text,
    opacity: 0.7,
  },
  readCategoryTag: {
    color: '#9ca3af',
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
  readLabel: {
    fontSize: 11,
    color: '#9ca3af',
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
    fontSize: fontSize.body,
    color: colors.muted,
    textAlign: 'center',
    marginTop: spacing.xl,
  },
  drawerFooter: {
    borderTopWidth: 1,
    borderTopColor: colors.border,
    paddingVertical: spacing.md,
    paddingHorizontal: spacing.lg,
    alignItems: 'center',
  },
  historyButton: {
    paddingVertical: spacing.xs,
    paddingHorizontal: spacing.md,
  },
  historyButtonText: {
    fontSize: 12,
    fontWeight: '600',
    color: colors.primary,
  },
});
