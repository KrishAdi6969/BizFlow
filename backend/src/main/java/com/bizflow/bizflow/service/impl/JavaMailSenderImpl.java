package com.bizflow.bizflow.service.impl;

import com.bizflow.bizflow.service.PasswordResetMailer;
import com.bizflow.bizflow.utils.PasswordResetRequestedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;


@Slf4j
@Component
public class JavaMailSenderImpl implements PasswordResetMailer {

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String from;
    private final long otpTtlMinutes;

    @Autowired
    public JavaMailSenderImpl(ObjectProvider<JavaMailSender> mailSender,
                              @Value("${app.mail.from:no-reply@bizflow.com}") String from,
                              @Value("${app.password-reset.otp-ttl-minutes:10}") long otpTtlMinutes) {
        this.mailSender = mailSender;
        this.from = from;
        this.otpTtlMinutes = otpTtlMinutes;
    }


    @Override
    @Async
    @TransactionalEventListener
    public void send(PasswordResetRequestedEvent event) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            log.warn("Mail is not configured (spring.mail.host); password reset email was not sent");
            log.debug("Password reset code for {}: {}", event.email(), event.otp());
            return;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(event.email());
        message.setSubject("Your BizFlow password reset code");
        message.setText("""
                We received a request to reset the password for your BizFlow account.

                Your password reset code is:

                    %s

                Enter this code in the BizFlow app to choose a new password. It can be used once and expires in %d minutes.

                If you did not request this, you can ignore this email. Your password will not change.
                """.formatted(event.otp(), otpTtlMinutes));
        try {
            sender.send(message);
        } catch (MailException ex) {
            log.error("Failed to send password reset email", ex);
        }
    }
}
