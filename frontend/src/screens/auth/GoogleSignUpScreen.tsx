import { useState } from 'react';
import { StyleSheet, View } from 'react-native';
import {
  Banner,
  Description,
  ListOption,
  Logo,
  Screen,
} from '../../components';
import { useAuth } from '../../context/AuthContext';
import { useAfterDelay } from '../../hooks/useAfterDelay';
import { useSubmit } from '../../hooks/useSubmit';
import { authService } from '../../services/auth/authService';
import { spacing } from '../../theme';

/**
 * GoogleSignUpScreen - Google OAuth Flow (User Story #4)
 *
 * Implements Acceptance Criteria from GitLab issue #4:
 * - AC 1: Display sign-up options / Google account selection
 * - AC 2: Sign up using a Google account -> redirects to Google authentication flow,
 *   creates account and navigates to the dashboard
 * - AC 4: Handle sign-up failures -> shows error message banner with retry capability
 *
 * Matches Figma export `SignUpGoogle.txt`:
 * - App Logo
 * - Description: "Choose a Google account to continue."
 * - Account options using `ListOption`
 * - Success banner: "Account created. Redirecting to home..."
 *
 * INTEGRATION NOTE:
 * When connecting production Google Sign-In, invoke `@react-native-google-signin/google-signin`
 * inside `handleSelectAccount` to acquire the ID token, then exchange it via `authService.signInWithGoogle()`.
 */
export function GoogleSignUpScreen() {
  const { signIn } = useAuth();
  const { error, submitting, run } = useSubmit();
  const [success, setSuccess] = useState(false);
  const delay = useAfterDelay(1200);

  const handleSelectAccount = (_accountName: string) => {
    if (submitting || success) {
      return;
    }
    run(async () => {
      // In production, exchange Google OAuth credential with Spring Boot backend
      await authService.signInWithGoogle();
      setSuccess(true);
      delay(() => {
        signIn();
      });
    });
  };

  return (
    <Screen title="Google Sign-In">
      <Logo />

      <Description>Choose a Google account to continue.</Description>

      <View style={styles.optionsList}>
        <ListOption
          title="example.user@gmail.com"
          onPress={() => handleSelectAccount('example.user@gmail.com')}
        />
        <ListOption
          title="Use another account"
          onPress={() => handleSelectAccount('another')}
        />
      </View>

      {error && <Banner message={error} variant="error" />}

      {success && (
        <Banner
          message="Account created. Redirecting to home..."
          variant="success"
        />
      )}
    </Screen>
  );
}

const styles = StyleSheet.create({
  optionsList: {
    marginBottom: spacing.md,
  },
});
