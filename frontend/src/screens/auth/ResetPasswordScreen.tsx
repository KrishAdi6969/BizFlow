import { StyleSheet, View } from 'react-native';
import {
  Banner,
  Button,
  Description,
  EmailField,
  Screen,
  TextLink,
} from '../../components';
import { useForm } from '../../hooks/useForm';
import { useAppNavigation } from '../../navigation/routes';
import { authService } from '../../services/auth/authService';
import { spacing } from '../../theme';
import { validateEmail } from '../../utils/validation';

/**
 * ResetPasswordScreen - Request Password Reset Code (User Story #3)
 *
 * Implements Acceptance Criteria from GitLab issue #3:
 * - AC 1: Request a password reset -> presents field to enter registered email address
 * - AC 2: Submit registered email -> calls POST /api/v1/auth/password/forgot, then opens
 *   NewPassword with the email carried over so the user only types the code
 * - AC 3: Handle unregistered or invalid email gracefully (backend replies the same either way)
 *
 * Based on Figma export `ResetRequest.txt`:
 * - ScreenHeader: "Reset password"
 * - Description: "Enter your email and we will send a reset code."
 * - EmailField
 * - Primary Button: "Send reset code"
 */
export function ResetPasswordScreen() {
  const navigation = useAppNavigation();

  const { field, handleSubmit, submitError, submitting } = useForm(
    { email: '' },
    values => ({
      email: validateEmail(values.email),
    }),
  );

  const goToNewPassword = (email: string) =>
    navigation.navigate('NewPassword', { email: email.trim() });

  const onSendResetCode = async (values: { email: string }) => {
    await authService.requestPasswordReset(values);
    goToNewPassword(values.email);
  };

  // For users who already received a code and came back to this screen
  const onAlreadyHaveCode = async (values: { email: string }) => {
    goToNewPassword(values.email);
  };

  return (
    <Screen title="Reset password" variant="form">
      <Description>
        Enter your email and we will send a reset code.
      </Description>

      <EmailField {...field('email')} />

      {submitError && <Banner message={submitError} variant="error" />}

      <View style={styles.buttonContainer}>
        <Button
          title="Send reset code"
          onPress={handleSubmit(onSendResetCode)}
          loading={submitting}
        />
      </View>

      <View style={styles.footer}>
        <TextLink
          title="Already have a code? Set new password"
          onPress={handleSubmit(onAlreadyHaveCode)}
        />
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  buttonContainer: {
    marginTop: spacing.sm,
  },
  footer: {
    marginTop: spacing.xl,
    alignItems: 'center',
  },
});
