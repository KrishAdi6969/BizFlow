import { useState } from 'react';
import { Modal, Pressable, StyleSheet, Text, View } from 'react-native';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { Screen } from '../../components/Screen';
import type { RootStackParamList } from '../../navigation/routes';
import { useAuditReports } from './AuditReports';
import { AuditButton, auditStyles } from './auditStyles';

type Props = NativeStackScreenProps<RootStackParamList, 'AuditReportDetails'>;

export function AuditReportDetailsScreen({ navigation, route }: Props) {
  const { reports, deleteReport } = useAuditReports();
  const [confirming, setConfirming] = useState(false);
  const report = reports.find(item => item.id === route.params.reportId);

  if (!report) {
    return (
      <Screen title="Report details">
        <Text style={auditStyles.label}>Report unavailable.</Text>
      </Screen>
    );
  }

  return (
    <Screen title={report.title}>
      <ReportField
        label="Source"
        value={report.source === 'pdf' ? 'PDF upload' : 'Manual entry'}
      />
      <ReportField label="Date" value={report.date} />
      {report.source === 'pdf' ? (
        <>
          <Text style={[auditStyles.heading, styles.fieldsHeading]}>
            Extracted fields (provisional)
          </Text>
          <Text style={styles.notice}>
            Extraction fields are not specified - provisional.
          </Text>
        </>
      ) : (
        <>
          <ReportField label="Auditor" value={report.auditor} />
          {!!report.findings && (
            <ReportField
              label="Findings (provisional)"
              value={report.findings}
            />
          )}
          {!!report.amount && (
            <ReportField label="Amount (provisional)" value={report.amount} />
          )}
        </>
      )}
      <AuditButton
        title="Delete report"
        variant="danger"
        onPress={() => setConfirming(true)}
        style={report.source === 'pdf' ? styles.pdfDelete : styles.manualDelete}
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
              {report.title} will be removed from saved reports.
            </Text>
            <AuditButton
              title="Cancel"
              variant="outline"
              onPress={() => setConfirming(false)}
            />
            <AuditButton
              title="Delete report"
              variant="danger"
              onPress={() => {
                setConfirming(false);
                deleteReport(report.id);
                navigation.goBack();
              }}
            />
          </View>
        </View>
      </Modal>
    </Screen>
  );
}

function ReportField({ label, value }: { label: string; value: string }) {
  return (
    <View style={styles.field}>
      <Text style={auditStyles.label}>{label}</Text>
      <Text style={auditStyles.value}>{value}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  field: {
    gap: 3,
    paddingBottom: 10,
    marginBottom: 11,
    borderBottomWidth: 1,
    borderBottomColor: '#cbd5e1',
  },
  fieldsHeading: { marginTop: 6, marginBottom: 11 },
  notice: {
    minHeight: 60,
    paddingHorizontal: 14,
    paddingVertical: 12,
    borderRadius: 8,
    backgroundColor: '#fef3c7',
    color: '#92400e',
    fontSize: 13,
    fontWeight: '500',
  },
  pdfDelete: { marginTop: 232 },
  manualDelete: { marginTop: 24 },
  modal: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    padding: 24,
  },
  backdrop: {
    ...StyleSheet.absoluteFill,
    backgroundColor: '#111827',
    opacity: 0,
  },
  dialog: {
    width: '100%',
    maxWidth: 400,
    padding: 20,
    gap: 12,
    backgroundColor: '#fff',
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#cbd5e1',
    elevation: 6,
    boxShadow: '0 4px 16px #11182733',
  },
});
