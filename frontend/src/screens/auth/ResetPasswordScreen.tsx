import { useState } from 'react';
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
 * ResetPasswordScreen - Request Password Reset Link (User Story #3)
 *
 * Implements Acceptance Criteria from GitLab issue #3:
 * - AC 1: Request a password reset -> presents field to enter registered email address
 * - AC 2: Submit registered email -> invokes reset service, displays confirmation banner
 *   ("If an account exists, a link was sent.")
 * - AC 3: Handle unregistered or invalid email gracefully
 *
 * Matches Figma export `ResetRequest.txt`:
 * - ScreenHeader: "Reset password"
 * - Description: "Enter your email and we will send a reset link."
 * - EmailField
 * - Primary Button: "Send reset link"
 * - Confirmation Banner: "If an account exists, a link was sent."
 */
export function ResetPasswordScreen() {
  const navigation = useAppNavigation();
  const [success, setSuccess] = useState(false);

  const { field, handleSubmit, submitError, submitting } = useForm(
    { email: '' },
    values => ({
      email: validateEmail(values.email),
    }),
  );

  const onSendResetLink = async (values: { email: string }) => {
    setSuccess(false);
    await authService.requestPasswordReset(values);
    setSuccess(true);
  };

  return (
    <Screen title="Reset password">
      <Description>
        Enter your email and we will send a reset link.
      </Description>

      <EmailField {...field('email')} />

      {submitError && <Banner message={submitError} variant="error" />}

      {success && (
        <Banner
          message="If an account exists, a link was sent."
          variant="success"
        />
      )}

      <View style={styles.buttonContainer}>
        <Button
          title="Send reset link"
          onPress={handleSubmit(onSendResetLink)}
          loading={submitting}
        />
      </View>

      {/* Development / testing helper link allowing direct navigation to the NewPassword screen */}
      <View style={styles.footer}>
        <TextLink
          title="Received a reset link? Set new password"
          onPress={() => navigation.navigate('NewPassword')}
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
