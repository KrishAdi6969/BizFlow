import { StyleSheet, Text, View } from 'react-native';
import { colors, radius, spacing } from '../theme';

/**
 * Centered placeholder brand logo matching the Figma export specs (120x56px, #ccfbf1).
 *
 * Designed to be replaced with an `<Image source={require('...')}>` once final
 * graphic branding/SVGs for BizFlow are added to the assets folder.
 */
export function Logo() {
  return (
    <View style={styles.box}>
      <Text style={styles.text}>LOGO</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  box: {
    alignSelf: 'center',
    width: 120,
    height: 56,
    borderRadius: radius,
    backgroundColor: colors.primaryLight,
    alignItems: 'center',
    justifyContent: 'center',
    marginTop: spacing.xxl,
    marginBottom: spacing.xxl,
  },
  text: { fontSize: 15, fontWeight: '700', color: colors.primary },
});
