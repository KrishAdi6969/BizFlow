package com.bizflow.bizflow.service;


import com.bizflow.bizflow.utils.PasswordResetRequestedEvent;

/**
 * Emails the reset code. Runs asynchronously after the code is committed, so the forgot-password
 * response takes the same time and looks the same whether the account exists, and an SMTP
 * failure cannot surface to the caller.
 */
public interface PasswordResetMailer {

    /**
     * Sends the reset email. Without {@code spring.mail.host} configured there is no mail sender,
     * so the email is skipped with a warning (the code is logged at DEBUG for local testing only).
     */
    void send(PasswordResetRequestedEvent event);
}
