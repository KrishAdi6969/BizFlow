import { useNavigation } from '@react-navigation/native';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { useResponsive } from '../hooks/useResponsive';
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
 * be rendered standalone in custom non-scrollable modal screens. Aligns inner content
 * to `contentMaxWidth` on tablets to match `<Screen>`.
 *
 * Example usage:
 * ```tsx
 * <ScreenHeader title="Record Stock In" />
 * ```
 */
export function ScreenHeader({ title }: Props) {
  const navigation = useNavigation();
  const { isTablet, contentMaxWidth } = useResponsive();

  return (
    <View style={styles.bar}>
      <View
        style={[
          styles.inner,
          isTablet && styles.centered,
          isTablet && { maxWidth: contentMaxWidth },
        ]}
      >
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
    </View>
  );
}

const styles = StyleSheet.create({
  bar: {
    backgroundColor: colors.white,
    borderBottomWidth: 1,
    borderBottomColor: colors.borderLight,
    paddingHorizontal: spacing.xl,
    paddingVertical: spacing.md,
  },
  inner: {
    width: '100%',
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.md,
  },
  centered: {
    alignSelf: 'center',
  },
  back: { fontSize: 26, fontWeight: '500', color: colors.primary },
  title: { fontSize: fontSize.title, fontWeight: '600', color: colors.text },
});
