import { useCallback, useRef, useState } from 'react';
import { useFocusEffect } from '@react-navigation/native';
import { auditReportService } from '../../services/auditReportService';
import { Pressable, StyleSheet, Text } from 'react-native';
import { Screen } from '../../components/Screen';
import { useAppNavigation } from '../../navigation/routes';
import { useAuditReports } from './AuditReports';
import { AuditButton, auditStyles } from './auditStyles';
import { colors } from '../../theme';

export function AuditScreen() {
  const navigation = useAppNavigation();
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
    <Screen title="Audit">
      <AuditButton
        title="Upload PDF"
        large
        onPress={() => navigation.navigate('AuditUpload')}
      />
      <AuditButton
        title="Enter details manually"
        large
        variant="outline"
        onPress={() => navigation.navigate('AuditManualEntry')}
        style={styles.manualButton}
      />
      <Text
        accessibilityRole="header"
        style={[auditStyles.heading, styles.reportsHeading]}
      >
        Saved reports
      </Text>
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
      {!loading && !error && reports.map(report => (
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
    </Screen>
  );
}

const styles = StyleSheet.create({
  manualButton: { marginTop: 12 },
  reportsHeading: { marginTop: 24, marginBottom: 12 },
  report: {
    minHeight: 52,
    paddingHorizontal: 14,
    paddingVertical: 8,
    marginBottom: 10,
    borderRadius: 8,
    backgroundColor: colors.inputBackground,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
  },
  reportName: { flex: 1, fontSize: 15, fontWeight: '500', color: colors.text },
  chevron: { fontSize: 20, color: colors.muted },
});
