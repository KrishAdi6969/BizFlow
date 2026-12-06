package com.bizflow.bizflow.service.authentication;

import com.bizflow.bizflow.integration.google.GoogleUser;

import com.bizflow.bizflow.integration.google.GoogleIdTokenVerifier;

import com.bizflow.bizflow.dto.AuthTokenResponse;
import com.bizflow.bizflow.dto.EmailAndPasswordSignUp;
import com.bizflow.bizflow.dto.SignUpResponse;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.repository.AuthRepository;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.stubbing.Answer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Runs against the real MySQL schema built by Liquibase. Repository tests roll back in the test transaction.
 * The {@code loginWithGoogle_*} tests run without one ({@code NOT_SUPPORTED}) so GoogleAuthService has to open
 * and commit its own transaction, as in production; the rows they commit are deleted in {@link #cleanUp()}.
 */
@SpringBootTest
@Transactional
class GoogleAccountPersistenceTest {

    @MockitoSpyBean AuthRepository authRepository;
    @Autowired AuthenticationService authenticationService;
    @Autowired AuthorizationService authorizationService;
    @Autowired GoogleAuthService googleAuthService;
    @Autowired JwtService jwtService;
    @Autowired JdbcTemplate jdbc;

    // Never contacts Google; the service trusts whatever identity this returns.
    @MockitoBean GoogleIdTokenVerifier googleIdTokenVerifier;

    private final List<String> committedEmails = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        for (String email : committedEmails) {
            for (Long id : jdbc.queryForList("SELECT id FROM users WHERE email = ?", Long.class, email)) {
                List<Long> businesses = jdbc.queryForList("SELECT business_id FROM staffs WHERE user_id = ?", Long.class, id);
                jdbc.update("DELETE FROM password_reset_tokens WHERE user_id = ?", id);
                jdbc.update("DELETE FROM role_audit_logs WHERE target_user_id = ?", id);
                jdbc.update("DELETE FROM user_roles WHERE user_id = ?", id);
                jdbc.update("DELETE FROM staffs WHERE user_id = ?", id);
                jdbc.update("DELETE FROM users WHERE id = ?", id);
                businesses.forEach(businessId -> jdbc.update("DELETE FROM business WHERE id = ?", businessId));
            }
        }
    }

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
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void loginWithGoogle_Should_RevokeEarlierTokensAndIssueCurrentOnes_When_LinkingPasswordAccount() {
        String email = committedEmail();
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

    // Through the real proxies and no test transaction: registerUser (MANDATORY) joins the service's own one.
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void loginWithGoogle_Should_RegisterPasswordlessAccount_When_FirstSignIn() {
        String email = committedEmail();
        String sub = "sub-" + UUID.randomUUID();
        when(googleIdTokenVerifier.verify("id-token")).thenReturn(new GoogleUser(sub, email, "Alice", "Smith", null));

        AuthTokenResponse tokens = googleAuthService.loginWithGoogle("id-token");

        assertThat(jwtService.authenticate(tokens.accessToken(), String.valueOf(tokens.businessId())).getName())
                .isEqualTo(email);
        assertThat(authRepository.findByGoogleSub(sub)).get()
                .satisfies(user -> assertThat(user.getPassword()).isNull());
    }

    // The first attempt misses the row another request committed meanwhile, its insert hits the unique key,
    // that transaction rolls back and the retry finds the account.
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void loginWithGoogle_Should_SignInOnRetry_When_ConcurrentSignInCommittedTheAccountFirst() {
        String email = committedEmail();
        String sub = "sub-" + UUID.randomUUID();
        when(googleIdTokenVerifier.verify("id-token")).thenReturn(new GoogleUser(sub, email, "Alice", "Smith", null));
        AuthTokenResponse first = googleAuthService.loginWithGoogle("id-token");
        clearInvocations(authRepository);
        // The spy wraps a JDK proxy, so "real" calls go through its default answer, which delegates to the bean.
        Answer<?> realRepository = mockingDetails(authRepository).getMockCreationSettings().getDefaultAnswer();
        doReturn(Optional.empty()).doAnswer(realRepository).when(authRepository).findByGoogleSub(sub);
        doReturn(Optional.empty()).doAnswer(realRepository).when(authRepository).findByEmailIgnoreCase(email);

        AuthTokenResponse second = googleAuthService.loginWithGoogle("id-token");

        assertThat(second.businessId()).isEqualTo(first.businessId());
        verify(authRepository, times(2)).findByGoogleSub(sub);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, email)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM staffs s JOIN users u ON u.id = s.user_id WHERE u.email = ?",
                Integer.class, email)).isEqualTo(1);
    }

    private String committedEmail() {
        String email = uniqueEmail();
        committedEmails.add(email);
        return email;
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
