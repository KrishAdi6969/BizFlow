package com.bizflow.bizflow.service;

import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.repository.AuthRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runs against the real MySQL schema built by Liquibase. */
@SpringBootTest
@Transactional
class GoogleAccountPersistenceTest {

    @Autowired AuthRepository authRepository;

    @Test
    void save_Should_StoreUserWithoutPassword_And_FindByGoogleSub() {
        String sub = "sub-" + UUID.randomUUID();
        User saved = authRepository.saveAndFlush(googleUser(uniqueEmail(), sub));

        assertThat(authRepository.findByGoogleSub(sub))
                .get()
                .satisfies(found -> {
                    assertThat(found.getId()).isEqualTo(saved.getId());
                    assertThat(found.getPassword()).isNull();
                });
    }

    @Test
    void findByEmailIgnoreCase_Should_MatchRegardlessOfCase() {
        String email = uniqueEmail();
        User saved = authRepository.saveAndFlush(googleUser(email, "sub-" + UUID.randomUUID()));

        assertThat(authRepository.findByEmailIgnoreCase(email.toUpperCase()))
                .get().extracting(User::getId).isEqualTo(saved.getId());
    }

    @Test
    void save_Should_Fail_When_GoogleSubAlreadyLinkedToAnotherUser() {
        String sub = "sub-" + UUID.randomUUID();
        authRepository.saveAndFlush(googleUser(uniqueEmail(), sub));

        assertThatThrownBy(() -> authRepository.saveAndFlush(googleUser(uniqueEmail(), sub)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private static User googleUser(String email, String sub) {
        return User.builder()
                .email(email)
                .googleSub(sub)
                .enabled(true)
                .accountLocked(false)
                .build();
    }

    private static String uniqueEmail() {
        return "google-" + UUID.randomUUID() + "@example.com";
    }
}
