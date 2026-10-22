import { StyleSheet, Text, View } from 'react-native';
import {
  Banner,
  Button,
  EmailField,
  Screen,
  TextField,
  TextLink,
} from '../../components';
import { useAuth } from '../../context/AuthContext';
import { useForm } from '../../hooks/useForm';
import { useAppNavigation } from '../../navigation/routes';
import { authService } from '../../services/auth/authService';
import { colors, spacing } from '../../theme';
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
    <Screen title="Create account">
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
        />

        <Text style={styles.orText}>or</Text>

        <Button
          title="Sign up with Google"
          variant="outline"
          onPress={() => navigation.navigate('GoogleSignUp')}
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
  buttonGroup: {
    marginTop: spacing.sm,
    gap: spacing.sm,
  },
  orText: {
    textAlign: 'center',
    color: colors.muted,
    fontSize: 13,
    marginVertical: 4,
  },
  footer: {
    marginTop: spacing.xl,
    alignItems: 'center',
  },
});
