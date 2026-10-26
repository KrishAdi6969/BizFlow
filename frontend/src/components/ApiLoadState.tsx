import { Text, View } from 'react-native';
import { Banner } from './Banner';
import { Button } from './Button';
import { colors, fontSize, spacing } from '../theme';

type Props = {
  loading: boolean;
  error?: string;
  retry: () => void;
  empty?: boolean;
  emptyMessage?: string;
};
export function ApiLoadState({
  loading,
  error,
  retry,
  empty,
  emptyMessage,
}: Props) {
  if (loading) {
    return (
      <Text
        accessibilityRole="alert"
        style={{
          color: colors.muted,
          fontSize: fontSize.body,
          marginBottom: spacing.md,
        }}
      >
        Loading...
      </Text>
    );
  }
  if (error) {
    return (
      <View>
        <Banner variant="error" message={error} />
        <Button title="Retry" variant="outline" onPress={retry} />
      </View>
    );
  }
  if (empty) {
    return (
      <Text style={{ color: colors.muted, marginBottom: spacing.md }}>
        {emptyMessage}
      </Text>
    );
  }
  return null;
}
