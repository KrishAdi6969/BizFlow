import { Pressable, StyleSheet, Text, View } from 'react-native';
import { colors, radius, spacing } from '../../theme';
import { formatAlertTimestamp } from '../../utils/alertFormat';
import { alertSeverityStyles } from './alertSeverityStyles';
import type { AlertItem } from '../../types/alert';

/**
 * Renders a single alert card. Unread cards use vivid severity backgrounds and
 * a left accent bar; read cards use a neutral muted surface so history stays
 * clearly distinct from active notifications.
 */
export function AlertCard({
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
    ? alertSeverityStyles.readCard
    : isCritical
      ? alertSeverityStyles.criticalCard
      : isWarning
        ? alertSeverityStyles.warningCard
        : alertSeverityStyles.infoCard;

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
  alertCard: {
    padding: spacing.md,
    borderRadius: radius,
    minHeight: 44,
    justifyContent: 'center',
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
    color: colors.criticalText,
  },
  warningText: {
    color: colors.warningText,
  },
  infoText: {
    color: colors.text,
  },
  readTitleText: {
    color: colors.muted,
    fontWeight: '500',
  },
  alertSubtext: {
    fontSize: 12,
    color: colors.textSecondary,
    marginTop: 3,
  },
  readSubtext: {
    color: colors.textDisabled,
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
    color: colors.textDisabled,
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
    color: colors.textDisabled,
  },
});
