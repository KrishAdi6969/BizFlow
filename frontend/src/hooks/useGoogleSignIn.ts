import { useAuth } from '../context/AuthContext';
import { authService } from '../services/auth/authService';
import { useSubmit } from './useSubmit';

/**
 * Runs the native Google sign-in flow and opens a BizFlow session on success.
 *
 * Shared by LoginScreen and SignUpScreen: the backend signs in a linked account,
 * links an existing one, or creates a new account, so both screens do the same thing.
 * - `submitting` drives the button spinner.
 * - `error` holds a user-facing message for a `Banner` (not set when the user cancels).
 *
 * Example usage:
 * ```tsx
 * const google = useGoogleSignIn();
 *
 * {google.error && <Banner message={google.error} variant="error" />}
 * <Button
 *   title="Continue with Google"
 *   variant="outline"
 *   icon={<GoogleIcon />}
 *   onPress={google.signInWithGoogle}
 *   loading={google.submitting}
 * />
 * ```
 */
export function useGoogleSignIn() {
  const { signIn } = useAuth();
  const { error, submitting, run } = useSubmit();

  const signInWithGoogle = () =>
    run(async () => {
      const session = await authService.signInWithGoogle();
      if (!session) {
        return;
      }

      // Backend doesn't send user info or roles with the token yet,
      // so default to BUSINESS_OWNER like the email/password login does.
      await signIn(
        {
          id: session.email,
          email: session.email,
          fullName: session.fullName || session.email.split('@')[0],
          role: 'BUSINESS_OWNER',
          businessId: session.businessId,
        },
        session.token,
        session.businessId,
      );
    });

  return { signInWithGoogle, error, submitting };
}
