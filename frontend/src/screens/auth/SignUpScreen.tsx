import { StyleSheet, View } from 'react-native';
import {
  Banner,
  Button,
  EmailField,
  GoogleIcon,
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
import {
  validateEmail,
  validateNewPassword,
  validatePasswordMatch,
  validateRequired,
} from '../../utils/validation';

/**
 * SignUpScreen - Email & Password Registration (User Story #5)
 *
 * Implements Acceptance Criteria from GitLab issue #5:
 * - AC 1: Display sign-up options (Google button, email fields, and login link)
 *   "Continue with Google" (User Story #4) runs the native Google flow via `useGoogleSignIn`;
 *   the backend creates the account on first Google sign-in. Each button is disabled
 *   while the other flow is running.
 * - AC 2: Form fields for full name, email, password, and confirm password
 * - AC 3: Required field validations
 * - AC 4: Validate email address format and password criteria (>= 8 chars)
 * - AC 6: Handle already registered email addresses (via submitError banner)
 * - AC 7: Password visibility show/hide toggle inside TextField
 * - AC 8: Handle registration failures gracefully
 *
 * Replaces hardcoded Figma pixel coordinates from `SignUp.txt` with responsive Screen layout.
 */
export function SignUpScreen() {
  const navigation = useAppNavigation();
  const { signIn } = useAuth();
  const google = useGoogleSignIn();

  const { field, handleSubmit, submitError, submitting } = useForm(
    {
      firstName: '',
      lastName: '',
      email: '',
      password: '',
      confirmPassword: '',
    },
    values => ({
      firstName: validateRequired(values.firstName, 'First Name'),
      lastName: validateRequired(values.lastName, 'Last Name'),
      email: validateEmail(values.email),
      password: validateNewPassword(values.password),
      confirmPassword: validatePasswordMatch(
        values.password,
        values.confirmPassword,
      ),
    }),
  );

  const onSignUp = async (values: {
    firstName: string;
    lastName: string;
    email: string;
    password: string;
    confirmPassword: string;
  }) => {
    await authService.signUp({
      firstName: values.firstName,
      lastName: values.lastName,
      email: values.email,
      password: values.password,
      confirmPassword: values.confirmPassword,
    });

    // Backend signup doesn't return a token, so log in right away to get one
    const session = await authService.login({
      email: values.email,
      password: values.password,
    });

    await signIn(
      {
        id: session.email,
        email: session.email,
        fullName: `${values.firstName} ${values.lastName}`.trim(),
        role: 'BUSINESS_OWNER',
        businessId: session.businessId,
      },
      session.token,
      session.businessId,
    );
  };

  return (
    <Screen title="Create account" variant="form">
      <Button
        title="Continue with Google"
        variant="outline"
        icon={<GoogleIcon />}
        onPress={google.signInWithGoogle}
        loading={google.submitting}
        disabled={submitting}
      />

      {google.error && <Banner message={google.error} variant="error" />}

      <View style={styles.divider}>
        <OrDivider />
      </View>
      <TextField
        label="First name"
        placeholder="Jane"
        autoCapitalize="words"
        {...field('firstName')}
      />

      <TextField
        label="Last name"
        placeholder="Doe"
        autoCapitalize="words"
        {...field('lastName')}
      />

      <EmailField {...field('email')} />

      <TextField
        label="Password"
        placeholder="••••••••"
        secure
        hint="Min. 8 characters"
        {...field('password')}
      />

      <TextField
        label="Confirm password"
        placeholder="••••••••"
        secure
        {...field('confirmPassword')}
      />

      {submitError && <Banner message={submitError} variant="error" />}

      <View style={styles.buttonGroup}>
        <Button
          title="Sign up"
          onPress={handleSubmit(onSignUp)}
          loading={submitting}
          disabled={google.submitting}
        />
      </View>

      <View style={styles.footer}>
        <TextLink
          title="Already have an account? Log in"
          onPress={() => navigation.navigate('Login')}
        />
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  divider: {
    marginVertical: spacing.md,
  },
  buttonGroup: {
    marginTop: spacing.sm,
    gap: spacing.sm,
  },
  footer: {
    marginTop: spacing.xl,
    alignItems: 'center',
  },
});
