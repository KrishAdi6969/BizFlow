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
import { useResponsive } from '../hooks/useResponsive';
import { AlertCard } from './alerts/AlertCard';
import { styles } from './alerts/AlertsPanel.styles';
import type { AlertItem } from '../types/alert';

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
