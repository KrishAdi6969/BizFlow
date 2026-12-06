package com.bizflow.bizflow.service.passwordreset;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@SpringBootTest
class PasswordResetMailerTransactionTest {

    @Autowired private ApplicationEventPublisher events;
    @Autowired private PlatformTransactionManager transactions;
    @MockitoBean private JavaMailSender sender;

    @Test
    void sendsAfterCommitOnAnotherThread() throws Exception {
        var deliveryThread = new CompletableFuture<Thread>();
        doAnswer(invocation -> {
            deliveryThread.complete(Thread.currentThread());
            return null;
        }).when(sender).send(any(SimpleMailMessage.class));

        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            events.publishEvent(resetEvent());
            verifyNoInteractions(sender);
        });

        assertThat(deliveryThread.get(5, TimeUnit.SECONDS)).isNotSameAs(Thread.currentThread());
    }

    @Test
    void skipsDeliveryAfterRollback() {
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            events.publishEvent(resetEvent());
            status.setRollbackOnly();
        });

        verify(sender, after(250).never()).send(any(SimpleMailMessage.class));
    }

    private static PasswordResetRequestedEvent resetEvent() {
        return new PasswordResetRequestedEvent("alice@bizflow.com", "042817", Instant.now().plusSeconds(600));
    }
}
