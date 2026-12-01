import { StyleSheet } from 'react-native';
import { colors } from '../../theme';

/**
 * Card surfaces shared by every alert list (the AlertsPanel drawer and the
 * Settings > Notifications history). Unread cards get a severity tint and a
 * left accent bar; read cards fall back to a neutral bordered surface.
 */
export const alertSeverityStyles = StyleSheet.create({
  criticalCard: {
    backgroundColor: colors.criticalSurface,
    borderLeftWidth: 3,
    borderLeftColor: colors.error,
  },
  warningCard: {
    backgroundColor: colors.warningLight,
    borderLeftWidth: 3,
    borderLeftColor: colors.warningAccent,
  },
  infoCard: {
    backgroundColor: colors.infoSurface,
    borderLeftWidth: 3,
    borderLeftColor: colors.primary,
  },
  readCard: {
    backgroundColor: colors.surfaceMuted,
    borderWidth: 1,
    borderColor: colors.border,
  },
});
