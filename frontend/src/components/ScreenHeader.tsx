import { useNavigation } from '@react-navigation/native';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { colors, fontSize, spacing } from '../theme';

type Props = {
  /** Title text displayed next to the back chevron. */
  title: string;
};

/**
 * Top navigation bar with back chevron (`‹`), screen title, and bottom border divider.
 *
 * Automatically connects to React Navigation via `useNavigation().goBack`.
 * Normally used automatically when passing `title="..."` to `<Screen>`, but can also
 * be rendered standalone in custom non-scrollable modal screens.
 *
 * Example usage:
 * ```tsx
 * <ScreenHeader title="Record Stock In" />
 * ```
 */
export function ScreenHeader({ title }: Props) {
  const navigation = useNavigation();

  return (
    <View style={styles.container}>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel="Go back"
        onPress={navigation.goBack}
        hitSlop={spacing.md}
      >
        <Text style={styles.back}>‹</Text>
      </Pressable>
      <Text style={styles.title}>{title}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.md,
    paddingHorizontal: spacing.xl,
    paddingVertical: spacing.md,
    borderBottomWidth: 1,
    borderBottomColor: colors.border,
  },
  back: { fontSize: 26, fontWeight: '500', color: colors.primary },
  title: { fontSize: fontSize.title, fontWeight: '600', color: colors.text },
});
