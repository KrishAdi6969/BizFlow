import { useRef, useState } from 'react';
import {
  errorCodes,
  isErrorWithCode,
  keepLocalCopy,
  pick,
  types,
} from '@react-native-documents/picker';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { Screen } from '../../components/Screen';
import { useAppNavigation } from '../../navigation/routes';
import { auditReportService } from '../../services/auditReportService';
import { AuditButton, auditStyles } from './auditStyles';
import { colors } from '../../theme';

export function AuditUploadScreen() {
  const navigation = useAppNavigation();
  const [file, setFile] = useState<{ uri: string; name: string } | null>(null);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState('');
  const busy = useRef(false);

  async function choosePdf() {
    if (busy.current) {
      return;
    }
    busy.current = true;
    setError('');
    try {
      const [selected] = await pick({ type: [types.pdf] });
      if (!selected.name || !/\.pdf$/i.test(selected.name)) {
        throw new Error('Choose a file with a .pdf extension.');
      }
      let uri = selected.uri;
      if (uri.startsWith('content://')) {
        // Use a cache file so Android can determine the multipart part's length.
        const [copy] = await keepLocalCopy({
          destination: 'cachesDirectory',
          files: [{ uri, fileName: selected.name }],
        });
        if (copy.status !== 'success') {
          throw new Error(
            'Could not read the selected PDF. Please choose it again.',
          );
        }
        uri = copy.localUri;
      }
      setFile({ uri, name: selected.name });
    } catch (cause) {
      if (
        !isErrorWithCode(cause) ||
        cause.code !== errorCodes.OPERATION_CANCELED
      ) {
        setError(
          cause instanceof Error
            ? cause.message
            : 'Could not open the PDF picker.',
        );
      }
    } finally {
      busy.current = false;
    }
  }

  async function upload() {
    if (!file || busy.current) {
      return;
    }
    busy.current = true;
    setUploading(true);
    setError('');
    try {
      await auditReportService.upload(file);
      if (navigation.isFocused()) {
        navigation.goBack();
      }
    } catch (cause) {
      setError(
        cause instanceof Error ? cause.message : 'Could not upload the PDF.',
      );
    } finally {
      busy.current = false;
      setUploading(false);
    }
  }

  return (
    <Screen title="Upload report">
      <Pressable
        accessibilityRole="button"
        style={styles.picker}
        disabled={uploading}
        onPress={choosePdf}
      >
        <Text style={styles.pickerText}>Tap to choose a PDF</Text>
      </Pressable>
      {file && (
        <View style={styles.file}>
          <Text style={styles.filename}>{file.name}</Text>
          <Pressable
            accessibilityRole="button"
            accessibilityLabel="Remove selected PDF"
            hitSlop={8}
            disabled={uploading}
            onPress={() => {
              setFile(null);
              setError('');
            }}
          >
            <Text style={styles.pickerText}>{'\u00d7'}</Text>
          </Pressable>
        </View>
      )}
      <Text style={auditStyles.label}>Only PDF files are allowed.</Text>
      {error.length > 0 && (
        <Text accessibilityRole="alert" style={auditStyles.label}>
          {error}
        </Text>
      )}
      <AuditButton
        title={uploading ? 'Uploading...' : 'Upload'}
        disabled={!file || uploading}
        onPress={upload}
      />
    </Screen>
  );
}

const styles = StyleSheet.create({
  picker: {
    minHeight: 160,
    borderRadius: 12,
    borderWidth: 1,
    borderStyle: 'dashed',
    borderColor: colors.border,
    backgroundColor: colors.inputBackground,
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: 16,
  },
  pickerText: { fontSize: 14, color: colors.muted },
  file: {
    minHeight: 44,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
    marginBottom: 12,
    paddingHorizontal: 14,
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: 8,
  },
  filename: { flex: 1, fontSize: 13, fontWeight: '500', color: colors.text },
});
