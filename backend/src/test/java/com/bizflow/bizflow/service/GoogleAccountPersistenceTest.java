package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.AuthTokenResponse;
import com.bizflow.bizflow.dto.EmailAndPasswordSignUp;
import com.bizflow.bizflow.dto.SignUpResponse;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.repository.AuthRepository;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/** Runs against the real MySQL schema built by Liquibase. */
@SpringBootTest
@Transactional
class GoogleAccountPersistenceTest {

    @Autowired AuthRepository authRepository;
    @Autowired AuthenticationService authenticationService;
    @Autowired AuthorizationService authorizationService;
    @Autowired GoogleAuthService googleAuthService;
    @Autowired JwtService jwtService;

    // Never contacts Google; the service trusts whatever identity this returns.
    @MockitoBean GoogleIdTokenVerifier googleIdTokenVerifier;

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

    @Test
    void loginWithGoogle_Should_RevokeEarlierTokensAndIssueCurrentOnes_When_LinkingPasswordAccount() {
        String email = uniqueEmail();
        SignUpResponse signUp = authenticationService.createUser(
                new EmailAndPasswordSignUp("Alice", "Smith", email, "Passw0rd!", "Passw0rd!"));
        AuthTokenResponse earlier = authorizationService.issueTokens(email, signUp.roles());
        String businessId = String.valueOf(earlier.businessId());
        when(googleIdTokenVerifier.verify("id-token"))
                .thenReturn(new GoogleUser("sub-" + UUID.randomUUID(), email, "Alice", "Smith", "example.com"));

        AuthTokenResponse linked = googleAuthService.loginWithGoogle("id-token");

        assertThat(jwtService.authenticate(linked.accessToken(), businessId).getName()).isEqualTo(email);
        assertThat(jwtService.verifyRefreshToken(linked.refreshToken(), businessId)).isEqualTo(email);
        assertThatThrownBy(() -> jwtService.authenticate(earlier.accessToken(), businessId))
                .isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> jwtService.verifyRefreshToken(earlier.refreshToken(), businessId))
                .isInstanceOf(JwtException.class);
        assertThat(authRepository.findById(signUp.id())).get()
                .satisfies(user -> assertThat(user.getPassword()).isNull());
    }

    // Through the real proxies: registerUser (MANDATORY) joins the sign-in transaction.
    @Test
    void loginWithGoogle_Should_RegisterPasswordlessAccount_When_FirstSignIn() {
        String email = uniqueEmail();
        String sub = "sub-" + UUID.randomUUID();
        when(googleIdTokenVerifier.verify("id-token")).thenReturn(new GoogleUser(sub, email, "Alice", "Smith", null));

        AuthTokenResponse tokens = googleAuthService.loginWithGoogle("id-token");

        assertThat(jwtService.authenticate(tokens.accessToken(), String.valueOf(tokens.businessId())).getName())
                .isEqualTo(email);
        assertThat(authRepository.findByGoogleSub(sub)).get()
                .satisfies(user -> assertThat(user.getPassword()).isNull());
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
