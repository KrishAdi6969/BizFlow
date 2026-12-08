import { Image, ImageStyle, StyleProp, StyleSheet } from 'react-native';
import { colors, spacing } from '../theme';

const tealLogo = require('../assets/bizflow_teal.png');
const blackLogo = require('../assets/bizflow_black.png');
const whiteLogo = require('../assets/bizflow_white.png');

type Props = {
  /**
   * - `'auth'`: Full-size logo used on login and registration screens.
   * - `'header'`: Compact logo badge used in navigation headers.
   * @default 'auth'
   */
  variant?: 'auth' | 'header';
  /**
   * Color theme for the logo asset.
   * - `'primary'`: Darker green/teal brand color (#0f766e) matching the app theme.
   * - `'black'`: Black BizFlow logo.
   * - `'white'`: White BizFlow logo for dark backgrounds.
   * @default 'primary'
   */
  theme?: 'primary' | 'black' | 'white';
  /**
   * Optional custom style overrides.
   */
  style?: StyleProp<ImageStyle>;
};

/**
 * BizFlow brand logo component supporting auth screen and compact header variants.
 */
export function Logo({ variant = 'auth', theme = 'primary', style }: Props) {
  const isHeader = variant === 'header';
  const source =
    theme === 'white' ? whiteLogo : theme === 'black' ? blackLogo : tealLogo;

  return (
    <Image
      source={source}
      accessibilityRole="image"
      accessibilityLabel="BizFlow Logo"
      resizeMode="contain"
      style={[
        isHeader ? styles.headerLogo : styles.authLogo,
        theme === 'primary' && styles.primaryTint,
        style,
      ]}
    />
  );
}

const styles = StyleSheet.create({
  authLogo: {
    alignSelf: 'center',
    width: 180,
    height: 50,
    marginTop: spacing.xxl,
    marginBottom: spacing.xxl,
  },
  headerLogo: {
    width: 116,
    height: 32,
  },
  primaryTint: {
    tintColor: colors.primary,
  },
});
