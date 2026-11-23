import { useState } from 'react';
import { StyleSheet, View } from 'react-native';
import {
  Banner,
  Button,
  EmailField,
  GoogleIcon,
  Logo,
  OrDivider,
  Screen,
  TextField,
  TextLink,
} from '../../components';
import { useAuth } from '../../context/AuthContext';
import { useForm } from '../../hooks/useForm';
import { useGoogleSignIn } from '../../hooks/useGoogleSignIn';
import { useAppNavigation } from '../../navigation/routes';
import { authService } from '../../services/auth/authService';
import { spacing } from '../../theme';
import { validateEmail, validateRequired } from '../../utils/validation';

/**
 * LoginScreen - User Authentication (User Story #2)
 *
 * Implements Acceptance Criteria from GitLab issue #2:
 * - AC 1: Log in with valid credentials -> redirects to Home/dashboard via `signIn()`
 * - AC 2: Handle invalid credentials -> displays clear error banner ("Invalid email or password.")
 * - AC 3: Validate required fields -> field-level validation messages for email and password
 * - AC 4: Show or hide password -> interactive eye visibility toggle inside `TextField(secure=true)`
 *
 * Google sign-in (User Story #4): "Continue with Google" opens the native Google account
 * picker via `useGoogleSignIn`; cancelling it does nothing, failures show in the same error
 * banner as login errors. Each button is disabled while the other flow is running.
 *
 * Layout matches Figma exports `LoginPage.txt` and `LoginError.txt`:
 * - App Logo
 * - Email field & Password field
 * - "Forgot password?" link -> navigates to ResetPassword
 * - "Login" primary button
 * - "or" divider
 * - "Continue with Google" outline button -> native Google sign-in, then Home
 * - "No account? Sign up" footer link -> navigates to SignUp
 */
export function LoginScreen() {
  const navigation = useAppNavigation();
  const { signIn } = useAuth();
  const google = useGoogleSignIn();
  // One banner slot: show the error of whichever flow the user started last,
  // so a stale error from the other flow doesn't linger.
  const [lastFlow, setLastFlow] = useState<'email' | 'google'>('email');

  // useForm manages values, validation errors, and submission status
  const { field, handleSubmit, submitError, submitting } = useForm(
    { email: '', password: '' },
    values => ({
      email: validateEmail(values.email),
      password: validateRequired(values.password, 'Password'),
    }),
  );

  // Fired only when field validations pass
  const onLogin = async (values: { email: string; password: string }) => {
    const session = await authService.login(values);

    // Backend doesn't send user info or roles with the token yet,
    // so default to BUSINESS_OWNER and use the email for the name.
    await signIn(
      {
        id: session.email,
        email: session.email,
        fullName: session.email.split('@')[0],
        role: 'BUSINESS_OWNER',
        businessId: session.businessId,
      },
      session.token,
      session.businessId,
    );
  };

  const onLoginPress = () => {
    setLastFlow('email');
    handleSubmit(onLogin)();
  };

  const onGooglePress = () => {
    setLastFlow('google');
    google.signInWithGoogle();
  };

  const errorMessage = lastFlow === 'google' ? google.error : submitError;

  return (
    <Screen variant="form">
      <Logo />

      <EmailField {...field('email')} />

      <TextField
        label="Password"
        placeholder="••••••••"
        secure
        {...field('password')}
      />

      <View style={styles.forgotPasswordContainer}>
        <TextLink
          title="Forgot password?"
          onPress={() => navigation.navigate('ResetPassword')}
        />
      </View>

      {/* Displays server errors, invalid credentials, or Google sign-in failures */}
      {errorMessage && <Banner message={errorMessage} variant="error" />}

      <View style={styles.buttonGroup}>
        <Button
          title="Login"
          onPress={onLoginPress}
          loading={submitting}
          disabled={google.submitting}
        />
        <OrDivider />
        <Button
          title="Continue with Google"
          variant="outline"
          icon={<GoogleIcon />}
          onPress={onGooglePress}
          loading={google.submitting}
          disabled={submitting}
        />
      </View>

      <View style={styles.footer}>
        <TextLink
          title="No account? Sign up"
          onPress={() => navigation.navigate('SignUp')}
          style={styles.signUpLink}
        />
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  forgotPasswordContainer: {
    alignItems: 'flex-end',
    marginBottom: spacing.lg,
  },
  buttonGroup: {
    gap: spacing.md,
    marginTop: spacing.sm,
  },
  footer: {
    marginTop: spacing.xl,
    alignItems: 'center',
  },
  signUpLink: {
    fontSize: 13,
  },
});
