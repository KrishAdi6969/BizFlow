import { useState } from 'react';
import { StyleSheet, View } from 'react-native';
import {
  Banner,
  Button,
  Screen,
  TextField,
  TextLink,
} from '../../components';
import { useAfterDelay } from '../../hooks/useAfterDelay';
import { useForm } from '../../hooks/useForm';
import { useAppNavigation } from '../../navigation/routes';
import { authService } from '../../services/auth/authService';
import { spacing } from '../../theme';
import {
  validateNewPassword,
  validatePasswordMatch,
} from '../../utils/validation';

/**
 * NewPasswordScreen - Set New Account Password (User Story #3)
 *
 * Implements Acceptance Criteria from GitLab issue #3:
 * - AC 4: Set a new password -> opens link/view, enters new password, and confirms
 * - AC 5: Validate new password -> enforces minimum 8 characters requirement
 * - AC 6: Password confirmation must match -> validates matching password entries
 *
 * Matches Figma export `NewPassword.txt`:
 * - ScreenHeader: "New password"
 * - New password input with "Min. 8 characters" hint
 * - Confirm password input with "Passwords do not match" validation
 * - "Save password" primary button
 * - Success banner: "Password updated. Please log in." -> redirects to Login
 */
export function NewPasswordScreen() {
  const navigation = useAppNavigation();
  const [success, setSuccess] = useState(false);
  const delay = useAfterDelay(1500);

  const { field, handleSubmit, submitError, submitting } = useForm(
    { password: '', confirmPassword: '' },
    values => ({
      password: validateNewPassword(values.password),
      confirmPassword: validatePasswordMatch(values.password, values.confirmPassword),
    }),
  );

  const onSavePassword = async (values: { password: string }) => {
    setSuccess(false);
    await authService.resetPassword({ password: values.password });
    setSuccess(true);
    // Give user time to read the success banner before navigating to Login
    delay(() => {
      navigation.navigate('Login');
    });
  };

  return (
    <Screen title="New password">
      <TextField
        label="New password"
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
          title="Back to login"
          onPress={() => navigation.navigate('Login')}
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
