package com.bizflow.bizflow.service;

import com.bizflow.bizflow.service.impl.JavaMailSenderImpl;
import com.bizflow.bizflow.utils.PasswordResetRequestedEvent;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PasswordResetMailerTest {

    private static final String FROM = "no-reply@bizflow.com";
    private static final PasswordResetRequestedEvent EVENT =
            new PasswordResetRequestedEvent("alice@bizflow.com", "042817", Instant.parse("2026-10-24T12:10:00Z"));

    private final JavaMailSender mailSender = mock(JavaMailSender.class);

    @Test
    void send_Should_EmailResetCodeToTheUser() {
        mailer(mailSender).send(EVENT);

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(sent.capture());
        SimpleMailMessage message = sent.getValue();
        assertThat(message.getTo()).containsExactly("alice@bizflow.com");
        assertThat(message.getFrom()).isEqualTo(FROM);
        assertThat(message.getSubject()).isNotBlank();
        assertThat(message.getText())
                .contains("042817")
                .contains("10 minutes")
                .doesNotContain("http");
    }

    @Test
    void send_Should_NotThrow_When_MailServerFails() {
        doThrow(new MailSendException("SMTP down")).when(mailSender).send(any(SimpleMailMessage.class));

        // runs after the request has already answered, so a failure must only be logged
        assertThatCode(() -> mailer(mailSender).send(EVENT)).doesNotThrowAnyException();
    }

    @Test
    void send_Should_NotThrow_When_MailIsNotConfigured() {
        assertThatCode(() -> mailer(null).send(EVENT)).doesNotThrowAnyException();
    }

    @SuppressWarnings("unchecked")
    private static PasswordResetMailer mailer(JavaMailSender sender) {
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(sender);
        return new JavaMailSenderImpl(provider, FROM, 10);
    }
}
