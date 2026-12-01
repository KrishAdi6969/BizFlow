import { useState } from 'react';
import { Modal, Pressable, StyleSheet, Text, View } from 'react-native';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { Banner } from '../../components/Banner';
import { Screen } from '../../components/Screen';
import type { RootStackParamList } from '../../navigation/routes';
import { auditReportService } from '../../services/auditReportService';
import { auditReportFields } from './auditFields';
import { useAuditReports } from './AuditReports';
import { AuditButton, auditStyles } from './auditStyles';
import { colors } from '../../theme';

type Props = NativeStackScreenProps<RootStackParamList, 'AuditReportDetails'>;

export function AuditReportDetailsScreen({ navigation, route }: Props) {
  const { reports, deleteReport } = useAuditReports();
  const [confirming, setConfirming] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [deleteError, setDeleteError] = useState<string>();
  const report = reports.find(item => item.id === route.params.reportId);

  async function confirmDelete(id: string) {
    if (deleting) {
      return;
    }
    setDeleting(true);
    setDeleteError(undefined);
    try {
      await auditReportService.remove(id);
      setConfirming(false);
      deleteReport(id);
      navigation.goBack();
    } catch (error) {
      setConfirming(false);
      setDeleting(false);
      setDeleteError(
        error instanceof Error
          ? error.message
          : 'The report could not be deleted. Please try again.',
      );
    }
  }

  if (!report) {
    return (
      <Screen title="Report details">
        <Text style={auditStyles.label}>Report unavailable.</Text>
      </Screen>
    );
  }

  return (
    <Screen title={report.title}>
      {!!deleteError && <Banner variant="error" message={deleteError} />}
      <ReportField
        label="Source"
        value={report.source === 'pdf' ? 'PDF upload' : 'Manual entry'}
      />
      {report.source === 'pdf' && (
        <>
          <ReportField label="File" value={report.filename} />
          <ReportField label="Uploaded" value={report.uploadedOn} />
          <Text style={[auditStyles.heading, styles.fieldsHeading]}>
            Extracted from PDF
          </Text>
          {!auditReportFields.some(
            field => field.name !== 'title' && report[field.name],
          ) && (
            <Text style={styles.notice}>
              No audit details could be read from this PDF. It may be a scanned
              image, or not label its fields (for example "Auditor: Jane Doe").
            </Text>
          )}
        </>
      )}
      {auditReportFields.map(field =>
        report.source === 'manual' && !report[field.name] ? null : (
          <ReportField
            key={field.name}
            label={field.label}
            value={report[field.name] || NOT_FOUND}
            missing={!report[field.name]}
          />
        ),
      )}
      <AuditButton
        title="Delete report"
        variant="danger"
        onPress={() => setConfirming(true)}
        style={styles.deleteButton}
      />
      <Modal
        transparent
        visible={confirming}
        animationType="fade"
        onRequestClose={() => setConfirming(false)}
      >
        <View style={styles.modal}>
          <Pressable
            accessible={false}
            style={styles.backdrop}
            onPress={() => setConfirming(false)}
          />
          <View accessibilityViewIsModal style={styles.dialog}>
            <Text accessibilityRole="header" style={auditStyles.heading}>
              Delete report?
            </Text>
            <Text style={auditStyles.label}>
              {report.source === 'pdf'
                ? `${report.title} and its uploaded PDF will be removed from saved reports.`
                : `${report.title} will be removed from saved reports.`}
            </Text>
            <AuditButton
              title="Cancel"
              variant="outline"
              disabled={deleting}
              onPress={() => setConfirming(false)}
            />
            <AuditButton
              title={deleting ? 'Deleting...' : 'Delete report'}
              variant="danger"
              disabled={deleting}
              onPress={() => confirmDelete(report.id)}
            />
          </View>
        </View>
      </Modal>
    </Screen>
  );
}

const NOT_FOUND = 'Not found in PDF';

function ReportField({
  label,
  value,
  missing = false,
}: {
  label: string;
  value: string;
  missing?: boolean;
}) {
  return (
    <View style={styles.field}>
      <Text style={auditStyles.label}>{label}</Text>
      <Text style={[auditStyles.value, missing && styles.missing]}>{value}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  field: {
    gap: 3,
    paddingBottom: 10,
    marginBottom: 11,
    borderBottomWidth: 1,
    borderBottomColor: colors.border,
  },
  fieldsHeading: { marginTop: 6, marginBottom: 11 },
  missing: { color: colors.muted, fontStyle: 'italic' },
  notice: {
    marginBottom: 11,
    paddingHorizontal: 14,
    paddingVertical: 12,
    borderRadius: 8,
    backgroundColor: colors.warningLight,
    color: colors.warningNoticeText,
    fontSize: 13,
    fontWeight: '500',
  },
  deleteButton: { marginTop: 24 },
  modal: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    padding: 24,
  },
  backdrop: {
    ...StyleSheet.absoluteFill,
    backgroundColor: colors.backdrop,
    opacity: 0,
  },
  dialog: {
    width: '100%',
    maxWidth: 400,
    padding: 20,
    gap: 12,
    backgroundColor: colors.white,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: colors.border,
    elevation: 6,
    boxShadow: `0 4px 16px ${colors.shadow}`,
  },
});
