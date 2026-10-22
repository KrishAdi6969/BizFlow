import { StyleSheet, Text, View } from 'react-native';
import { colors, radius, spacing } from '../theme';

type Props = {
  /**
   * - `'auth'`: Full-size logo used on login and registration screens.
   * - `'header'`: Compact logo badge used in navigation headers.
   * @default 'auth'
   */
  variant?: 'auth' | 'header';
};

/**
 * Brand logo component supporting full auth screen and compact header variants.
 */
export function Logo({ variant = 'auth' }: Props) {
  const isHeader = variant === 'header';

  return (
    <View style={[styles.box, isHeader ? styles.headerBox : styles.authBox]}>
      <Text style={[styles.text, isHeader ? styles.headerText : styles.authText]}>
        LOGO
      </Text>
    </View>
  );
}

const styles = StyleSheet.create({
  box: {
    borderRadius: radius,
    backgroundColor: colors.primaryLight,
    alignItems: 'center',
    justifyContent: 'center',
  },
  authBox: {
    alignSelf: 'center',
    width: 120,
    height: 56,
    marginTop: spacing.xxl,
    marginBottom: spacing.xxl,
  },
  headerBox: {
    width: 78,
    height: 40,
  },
  text: {
    fontWeight: '700',
    color: colors.primary,
  },
  authText: {
    fontSize: 15,
  },
  headerText: {
    fontSize: 13,
  },
});
