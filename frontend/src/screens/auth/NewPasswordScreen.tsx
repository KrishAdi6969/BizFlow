import { useState } from 'react';
import { StyleSheet, View } from 'react-native';
import { RouteProp, useRoute } from '@react-navigation/native';
import {
  Banner,
  Button,
  Description,
  Screen,
  TextField,
  TextLink,
} from '../../components';
import { useAfterDelay } from '../../hooks/useAfterDelay';
import { useForm } from '../../hooks/useForm';
import { useSubmit } from '../../hooks/useSubmit';
import { RootStackParamList, useAppNavigation } from '../../navigation/routes';
import { authService } from '../../services/auth/authService';
import { spacing } from '../../theme';
import {
  validateNewPassword,
  validateOtp,
  validatePasswordMatch,
} from '../../utils/validation';

/**
 * NewPasswordScreen - Set New Account Password (User Story #3)
 *
 * Implements Acceptance Criteria from GitLab issue #3:
 * - AC 4: Set a new password -> enters the emailed 6-digit code, new password, and confirms;
 *   calls POST /api/v1/auth/password/reset. The email comes from ResetPassword via route params.
 * - AC 5: Validate new password -> enforces minimum 8 characters requirement
 * - AC 6: Password confirmation must match -> validates matching password entries
 *
 * Based on Figma export `NewPassword.txt`, plus a reset code field:
 * - ScreenHeader: "New password"
 * - Reset code input (6 digits) with "Resend code" link
 * - New password input with "Min. 8 characters" hint
 * - Confirm password input with "Passwords do not match" validation
 * - "Save password" primary button
 * - Success banner: "Password updated. Please log in." -> redirects to Login
 */
export function NewPasswordScreen() {
  const navigation = useAppNavigation();
  const { email } = useRoute<RouteProp<RootStackParamList, 'NewPassword'>>().params;
  const [success, setSuccess] = useState(false);
  const [codeResent, setCodeResent] = useState(false);
  const delay = useAfterDelay(1500);
  const resend = useSubmit();

  const { field, handleSubmit, submitError, submitting } = useForm(
    { otp: '', password: '', confirmPassword: '' },
    values => ({
      otp: validateOtp(values.otp),
      password: validateNewPassword(values.password),
      confirmPassword: validatePasswordMatch(values.password, values.confirmPassword),
    }),
  );

  const onSavePassword = async (values: {
    otp: string;
    password: string;
    confirmPassword: string;
  }) => {
    setSuccess(false);
    await authService.resetPassword({ email, ...values });
    setSuccess(true);
    // Give user time to read the success banner before navigating to Login
    delay(() => {
      navigation.navigate('Login');
    });
  };

  const onResendCode = () =>
    resend.run(async () => {
      setCodeResent(false);
      await authService.requestPasswordReset({ email });
      setCodeResent(true);
    });

  return (
    <Screen title="New password" variant="form">
      <Description>
        If an account exists for {email}, we sent a 6-digit reset code to it.
      </Description>

      <TextField
        label="Reset code"
        placeholder="123456"
        keyboardType="number-pad"
        autoComplete="one-time-code"
        textContentType="oneTimeCode"
        maxLength={6}
        {...field('otp')}
      />

      <View style={styles.resendContainer}>
        <TextLink
          title={resend.submitting ? 'Sending…' : 'Resend code'}
          onPress={onResendCode}
        />
      </View>

      {resend.error && <Banner message={resend.error} variant="error" />}

      {codeResent && (
        <Banner message="A new code is on its way." variant="success" />
      )}

      <TextField
        label="New password"
        placeholder="••••••••"
        secure
        hint="Min. 8 characters, with upper and lower case letters, a number and a symbol"
        {...field('password')}
      />

      <TextField
        label="Confirm password"
        placeholder="••••••••"
        secure
        {...field('confirmPassword')}
      />

      {submitError && <Banner message={submitError} variant="error" />}

      {success && (
        <Banner
          message="Password updated. Please log in."
          variant="success"
        />
      )}

      <View style={styles.buttonContainer}>
        <Button
          title="Save password"
          onPress={handleSubmit(onSavePassword)}
          loading={submitting}
        />
      </View>

      <View style={styles.footer}>
        <TextLink
          title="Use a different email"
          onPress={() => navigation.goBack()}
        />
        <TextLink
          title="Back to login"
          onPress={() => navigation.navigate('Login')}
        />
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  resendContainer: {
    alignItems: 'flex-end',
    marginBottom: spacing.md,
  },
  buttonContainer: {
    marginTop: spacing.sm,
  },
  footer: {
    marginTop: spacing.xl,
    alignItems: 'center',
    gap: spacing.md,
  },
});
