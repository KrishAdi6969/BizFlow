import { useCallback, useRef, useState } from 'react';
import { useFocusEffect } from '@react-navigation/native';
import { auditReportService } from '../../services/auditReportService';
import { Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { Screen } from '../../components/Screen';
import { useResponsive } from '../../hooks/useResponsive';
import { useAppNavigation } from '../../navigation/routes';
import { cardRadius, colors, fontSize, shadows, spacing } from '../../theme';
import { useAuditReports } from './AuditReports';
import { AuditButton, auditStyles } from './auditStyles';

export function AuditScreen() {
  const navigation = useAppNavigation();
  const { isTablet } = useResponsive();
  const { reports, setSavedReports } = useAuditReports();
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const request = useRef<AbortController | null>(null);

  const loadReports = useCallback(() => {
    request.current?.abort();
    const controller = new AbortController();
    request.current = controller;
    setLoading(true);
    setError('');
    auditReportService
      .list(controller.signal)
      .then(saved => {
        if (!controller.signal.aborted) {
          setSavedReports(saved);
          setLoading(false);
        }
      })
      .catch(cause => {
        if (!controller.signal.aborted) {
          setError(
            cause instanceof Error
              ? cause.message
              : 'Could not load saved reports.',
          );
          setLoading(false);
        }
      });
  }, [setSavedReports]);

  useFocusEffect(
    useCallback(() => {
      loadReports();
      return () => request.current?.abort();
    }, [loadReports]),
  );

  return (
    /* Pin action buttons and section heading while scrolling only saved reports */
    <Screen title="Audit" scroll={false}>
      <View style={[styles.actions, isTablet && styles.actionsRow]}>
        <View style={isTablet ? styles.actionCell : undefined}>
          <AuditButton
            title="Upload PDF"
            large
            onPress={() => navigation.navigate('AuditUpload')}
          />
        </View>
        <View style={isTablet ? styles.actionCell : undefined}>
          <AuditButton
            title="Enter details manually"
            large
            variant="outline"
            onPress={() => navigation.navigate('AuditManualEntry')}
          />
        </View>
      </View>
      <Text
        accessibilityRole="header"
        style={[auditStyles.heading, styles.reportsHeading]}
      >
        Saved reports
      </Text>
      <ScrollView
        style={styles.listScroll}
        contentContainerStyle={styles.list}
        keyboardShouldPersistTaps="handled"
      >
        {loading && (
          <Text style={auditStyles.label}>Loading saved reports...</Text>
        )}
        {!!error && (
          <>
            <Text accessibilityRole="alert" style={auditStyles.label}>
              {error}
            </Text>
            <AuditButton title="Retry" variant="outline" onPress={loadReports} />
          </>
        )}
        {!loading && !error && reports.length === 0 && (
          <Text style={auditStyles.label}>No saved reports yet.</Text>
        )}
        {!loading &&
          !error &&
          reports.map(report => (
            <Pressable
              key={report.id}
              accessibilityRole="button"
              style={styles.report}
              onPress={() =>
                navigation.navigate('AuditReportDetails', { reportId: report.id })
              }
            >
              <Text style={styles.reportName}>
                {report.source === 'pdf' ? report.filename : report.title}
              </Text>
              <Text accessible={false} style={styles.chevron}>
                {'\u203a'}
              </Text>
            </Pressable>
          ))}
      </ScrollView>
    </Screen>
  );
}

const styles = StyleSheet.create({
  actions: { gap: spacing.md },
  actionsRow: { flexDirection: 'row' },
  actionCell: { flex: 1 },
  reportsHeading: { marginTop: spacing.xl, marginBottom: spacing.md },
  listScroll: { flex: 1 },
  list: { gap: spacing.sm, paddingBottom: spacing.sm },
  report: {
    minHeight: 54,
    paddingHorizontal: spacing.md,
    paddingVertical: spacing.sm,
    borderWidth: 1,
    borderColor: colors.borderLight,
    borderRadius: cardRadius,
    backgroundColor: colors.white,
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.md,
    ...shadows.card,
  },
  reportName: { flex: 1, fontSize: fontSize.button, fontWeight: '500', color: colors.text },
  chevron: { fontSize: fontSize.title, color: colors.muted },
});
