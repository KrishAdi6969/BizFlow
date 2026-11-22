import { useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { Screen } from '../../components/Screen';
import { useAppNavigation } from '../../navigation/routes';
import { useAuditReports } from './AuditReports';
import { AuditButton, auditStyles } from './auditStyles';

export function AuditUploadScreen() {
  const navigation = useAppNavigation();
  const { addReport } = useAuditReports();
  const [hasFile, setHasFile] = useState(false);

  function upload() {
    if (!hasFile) {
      return;
    }
    addReport({
      id: String(Date.now()),
      title: 'audit_q4',
      date: new Date().toLocaleDateString('en-GB'),
      source: 'pdf',
      filename: 'audit_q4.pdf',
    });
    navigation.goBack();
  }

  return (
    <Screen title="Upload report">
      <Pressable
        accessibilityRole="button"
        style={styles.picker}
        onPress={() => setHasFile(true)}
      >
        <Text style={styles.pickerText}>Tap to choose a PDF</Text>
      </Pressable>
      {hasFile && (
        <View style={styles.file}>
          <Text style={styles.filename}>audit_q4.pdf 1.2 MB</Text>
          <Pressable
            accessibilityRole="button"
            accessibilityLabel="Remove selected PDF"
            hitSlop={8}
            onPress={() => setHasFile(false)}
          >
            <Text style={styles.pickerText}>{'\u00d7'}</Text>
          </Pressable>
        </View>
      )}
      <Text style={auditStyles.label}>
        Only PDF files are allowed. This preview uses a sample PDF.
      </Text>
      <AuditButton title="Upload" disabled={!hasFile} onPress={upload} />
    </Screen>
  );
}

const styles = StyleSheet.create({
  picker: {
    minHeight: 160,
    borderRadius: 12,
    borderWidth: 1,
    borderStyle: 'dashed',
    borderColor: '#cbd5e1',
    backgroundColor: '#f1f5f9',
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: 16,
  },
  pickerText: { fontSize: 14, color: '#64748b' },
  file: {
    minHeight: 44,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
    marginBottom: 12,
    paddingHorizontal: 14,
    borderWidth: 1,
    borderColor: '#cbd5e1',
    borderRadius: 8,
  },
  filename: { flex: 1, fontSize: 13, fontWeight: '500', color: '#1f2937' },
});
