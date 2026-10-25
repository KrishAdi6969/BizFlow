package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.ResetPasswordRequest;
import org.springframework.web.server.ResponseStatusException;

/**
 * Forgotten-password flow: emails single-use, time-limited reset codes (OTP) and redeems them.
 */
public interface PasswordResetService {

    // Same message for unknown accounts and wrong, expired, used or locked-out codes, so nothing is revealed about which it was.
    String INVALID_OTP_MESSAGE = "The reset code is incorrect or has expired.";

    /**
     * Issues a reset code and triggers the reset email if an active account has this email.
     * Returns normally either way, so callers cannot learn which emails are registered.
     * Repeat requests inside the cooldown are ignored to stop the endpoint being used to flood an inbox.
     */
    void requestReset(String email);

    /**
     * Redeems a reset code: sets the new password, bumps the user's token version (revoking every
     * existing access and refresh token) and marks this and any other outstanding code as used.
     * A wrong code counts as a failed attempt; once the limit is reached the code stops working.
     *
     * @throws ResponseStatusException 400 if the account is unknown or disabled, or the code is wrong,
     *                                 expired, already used or locked out
     */
    void resetPassword(ResetPasswordRequest passwordRequest);
}
