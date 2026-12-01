import { Pressable, StyleSheet, Text, View } from 'react-native';
import { alertSeverityStyles } from '../../components/alerts/alertSeverityStyles';
import { AppAlert } from '../../services/alertService';
import { colors, radius, spacing } from '../../theme';
import { formatAlertTimestamp } from '../../utils/alertFormat';

/** Renders a single notification row on the full history screen. */
export function NotificationHistoryCard({
  item,
  onMarkRead,
}: {
  item: AppAlert;
  onMarkRead?: (id: number) => void;
}) {
  const isCritical = item.severity === 'CRITICAL';
  const isWarning = item.severity === 'WARNING';
  const isRead = item.read;

  const surface = isRead
    ? alertSeverityStyles.readCard
    : isCritical
      ? alertSeverityStyles.criticalCard
      : isWarning
        ? alertSeverityStyles.warningCard
        : alertSeverityStyles.infoCard;

  return (
    <View style={[styles.card, surface]}>
      <Text style={[styles.cardTitle, isRead && styles.readTitle]}>
        {item.title}
      </Text>
      <Text style={[styles.cardMessage, isRead && styles.readMessage]}>
        {item.message}
      </Text>
      <View style={styles.cardFooter}>
        <Text style={styles.cardMeta}>
          {item.category} · {formatAlertTimestamp(item.createdAt)}
        </Text>
        {!isRead && onMarkRead ? (
          <Pressable
            accessibilityRole="button"
            onPress={() => onMarkRead(item.id)}
          >
            <Text style={styles.markReadText}>Mark read</Text>
          </Pressable>
        ) : (
          <Text style={styles.readLabel}>Read</Text>
        )}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  card: {
    padding: spacing.md,
    borderRadius: radius,
  },
  cardTitle: {
    fontSize: 13,
    fontWeight: '600',
    color: colors.text,
  },
  readTitle: {
    color: colors.muted,
    fontWeight: '500',
  },
  cardMessage: {
    fontSize: 12,
    color: colors.textSecondary,
    marginTop: 3,
  },
  readMessage: {
    color: colors.textDisabled,
  },
  cardFooter: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    marginTop: spacing.xs,
  },
  cardMeta: {
    fontSize: 11,
    color: colors.muted,
  },
  markReadText: {
    fontSize: 11,
    fontWeight: '600',
    color: colors.primary,
  },
  readLabel: {
    fontSize: 11,
    color: colors.textDisabled,
  },
});
