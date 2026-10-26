import { useEffect, useRef } from 'react';
import {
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

export type AlertItem = {
  id: string;
  title: string;
  message?: string;
  type?: 'warning' | 'info';
};

type Props = {
  /** Controls visibility of the slide-in alerts drawer. */
  visible: boolean;
  /** Callback fired when user closes the panel via the close button or backdrop. */
  onClose: () => void;
  /** List of alerts to display in the drawer. */
  alerts?: AlertItem[];
};

const SCREEN_WIDTH = Dimensions.get('window').width;
const PANEL_WIDTH = Math.min(SCREEN_WIDTH * 0.78, 300);

/**
 * Slide-in notification drawer that animates from the right side of the screen
 * with a synchronized backdrop fade.
 */
export function AlertsPanel({ visible, onClose, alerts = [] }: Props) {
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

          <View style={styles.divider} />

          <ScrollView
            contentContainerStyle={styles.content}
            showsVerticalScrollIndicator={false}
          >
            {alerts.length > 0 ? (
              alerts.map(item => {
                const isWarning = item.type === 'warning';
                return (
                  <View
                    key={item.id}
                    style={[
                      styles.alertCard,
                      isWarning ? styles.warningCard : styles.infoCard,
                    ]}
                  >
                    <Text
                      style={[
                        styles.alertText,
                        isWarning ? styles.warningText : styles.infoText,
                      ]}
                    >
                      {item.title}
                    </Text>
                    {item.message && (
                      <Text style={styles.alertSubtext}>{item.message}</Text>
                    )}
                  </View>
                );
              })
            ) : (
              <Text style={styles.emptyText}>No alerts right now.</Text>
            )}
          </ScrollView>
        </Animated.View>
      </View>
    </Modal>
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
  title: {
    fontSize: 18,
    fontWeight: '600',
    color: colors.text,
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
  warningCard: {
    backgroundColor: '#fef3c7',
  },
  infoCard: {
    backgroundColor: colors.inputBackground,
  },
  alertText: {
    fontSize: 13,
    fontWeight: '500',
  },
  warningText: {
    color: '#d97706',
  },
  infoText: {
    color: colors.text,
  },
  alertSubtext: {
    fontSize: 11,
    color: colors.muted,
    marginTop: 2,
  },
  emptyText: {
    fontSize: 13,
    color: colors.muted,
    textAlign: 'center',
    marginTop: spacing.xl,
  },
});
