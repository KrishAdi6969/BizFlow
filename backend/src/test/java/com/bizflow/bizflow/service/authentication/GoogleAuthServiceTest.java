package com.bizflow.bizflow.service.authentication;

import com.bizflow.bizflow.integration.google.GoogleUser;

import com.bizflow.bizflow.integration.google.GoogleIdTokenVerifier;

import com.bizflow.bizflow.dto.AuthTokenResponse;
import com.bizflow.bizflow.entity.auth.Role;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.enums.RoleName;
import com.bizflow.bizflow.exception.GoogleAuthenticationException;
import com.bizflow.bizflow.repository.AuthRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GoogleAuthServiceTest {

    private static final String ID_TOKEN = "google.id.token";
    private static final String SUB = "112233445566778899";
    private static final String EMAIL = "alice@gmail.com";
    private static final String OTHER_EMAIL = "bob@bizflow.com";
    private static final GoogleUser GOOGLE_ALICE = new GoogleUser(SUB, EMAIL, "Alice", "Smith", null);
    private static final Set<RoleName> MANAGER = Set.of(RoleName.ROLE_BUSINESS_MANAGER);
    private static final AuthTokenResponse TOKENS =
            new AuthTokenResponse("access", "refresh", "Bearer", 900, 20L, MANAGER);

    @Mock private GoogleIdTokenVerifier googleIdTokenVerifier;
    @Mock private AuthRepository authRepository;
    @Mock private AuthenticationService authenticationService;
    @Mock private AuthorizationService authorizationService;
    @Mock private PlatformTransactionManager transactionManager;

    private GoogleAuthService service;

    @BeforeEach
    void setUp() {
        lenient().when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var accountSignIn = new GoogleAccountSignIn(authRepository, authenticationService, authorizationService);
        service = new GoogleAuthService(googleIdTokenVerifier, accountSignIn, transactionManager);
    }

    // ------------------------------------------------------------------
    // existing Google-linked account
    // ------------------------------------------------------------------

    @Test
    void loginWithGoogle_Should_ReturnTokens_When_GoogleAccountAlreadyLinked() {
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenReturn(GOOGLE_ALICE);
        when(authRepository.findByGoogleSub(SUB)).thenReturn(Optional.of(user(SUB, true, false)));
        when(authorizationService.issueTokens(EMAIL, MANAGER)).thenReturn(TOKENS);

        AuthTokenResponse response = service.loginWithGoogle(ID_TOKEN);

        assertThat(response).isEqualTo(TOKENS);
        verify(authRepository, never()).save(any());
        verifyNoInteractions(authenticationService);
    }

    @Test
    void loginWithGoogle_Should_KeepPasswordAndTokenVersion_When_GoogleAccountAlreadyLinked() {
        User linked = user(SUB, true, false);
        linked.setTokenVersion(3);
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenReturn(GOOGLE_ALICE);
        when(authRepository.findByGoogleSub(SUB)).thenReturn(Optional.of(linked));

        service.loginWithGoogle(ID_TOKEN);

        assertThat(linked.getPassword()).isEqualTo("$2a$10$hash");
        assertThat(linked.getTokenVersion()).isEqualTo(3);
    }

    @Test
    void loginWithGoogle_Should_Throw_When_LinkedAccountDisabled() {
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenReturn(GOOGLE_ALICE);
        when(authRepository.findByGoogleSub(SUB)).thenReturn(Optional.of(user(SUB, false, false)));

        assertThatThrownBy(() -> service.loginWithGoogle(ID_TOKEN))
                .isInstanceOf(GoogleAuthenticationException.class);

        verifyNoInteractions(authorizationService);
    }

    @Test
    void loginWithGoogle_Should_Throw_When_LinkedAccountLocked() {
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenReturn(GOOGLE_ALICE);
        when(authRepository.findByGoogleSub(SUB)).thenReturn(Optional.of(user(SUB, true, true)));

        assertThatThrownBy(() -> service.loginWithGoogle(ID_TOKEN))
                .isInstanceOf(GoogleAuthenticationException.class);

        verifyNoInteractions(authorizationService);
    }

    @Test
    void loginWithGoogle_Should_SignIn_When_LinkedSubHasNonGmailEmailWithoutHostedDomain() {
        User linked = user(SUB, true, false);
        linked.setEmail(OTHER_EMAIL);
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenReturn(new GoogleUser(SUB, OTHER_EMAIL, "Bob", "Jones", null));
        when(authRepository.findByGoogleSub(SUB)).thenReturn(Optional.of(linked));
        when(authorizationService.issueTokens(OTHER_EMAIL, MANAGER)).thenReturn(TOKENS);

        assertThat(service.loginWithGoogle(ID_TOKEN)).isEqualTo(TOKENS);
    }

    @Test
    void loginWithGoogle_Should_Throw_When_IdTokenInvalid() {
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenThrow(new GoogleAuthenticationException("bad token"));

        assertThatThrownBy(() -> service.loginWithGoogle(ID_TOKEN))
                .isInstanceOf(GoogleAuthenticationException.class);

        verifyNoInteractions(authRepository, authenticationService, authorizationService, transactionManager);
    }

    // Fetching Google's keys can be slow; no database connection may be held while it happens.
    @Test
    void loginWithGoogle_Should_VerifyTokenBeforeStartingTransaction() {
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenReturn(GOOGLE_ALICE);
        when(authRepository.findByGoogleSub(SUB)).thenReturn(Optional.of(user(SUB, true, false)));
        when(authorizationService.issueTokens(EMAIL, MANAGER)).thenReturn(TOKENS);

        service.loginWithGoogle(ID_TOKEN);

        InOrder inOrder = inOrder(googleIdTokenVerifier, transactionManager, authRepository, authorizationService);
        inOrder.verify(googleIdTokenVerifier).verify(ID_TOKEN);
        inOrder.verify(transactionManager).getTransaction(any());
        inOrder.verify(authRepository).findByGoogleSub(SUB);
        inOrder.verify(authorizationService).issueTokens(EMAIL, MANAGER);
        inOrder.verify(transactionManager).commit(any());
    }

    // ------------------------------------------------------------------
    // existing BizFlow account, not linked yet
    // ------------------------------------------------------------------

    @Test
    void loginWithGoogle_Should_LinkAndReturnTokens_When_EmailMatchesUnlinkedAccount() {
        User existing = user(null, true, false);
        existing.setEmail("Alice@Gmail.com"); // stored with different case
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenReturn(GOOGLE_ALICE);
        when(authRepository.findByGoogleSub(SUB)).thenReturn(Optional.empty());
        when(authRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(existing));
        when(authRepository.save(existing)).thenReturn(existing);
        when(authorizationService.issueTokens("Alice@Gmail.com", MANAGER)).thenReturn(TOKENS);

        AuthTokenResponse response = service.loginWithGoogle(ID_TOKEN);

        assertThat(response).isEqualTo(TOKENS);
        assertThat(existing.getGoogleSub()).isEqualTo(SUB);
        verify(authRepository).save(existing);
        verifyNoInteractions(authenticationService);
    }

    // Whoever registered the email before its owner signed in with Google must lose access (pre-account takeover).
    @Test
    void loginWithGoogle_Should_ClearPasswordAndBumpTokenVersion_When_LinkingExistingAccount() {
        User existing = user(null, true, false);
        existing.setTokenVersion(3);
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenReturn(GOOGLE_ALICE);
        when(authRepository.findByGoogleSub(SUB)).thenReturn(Optional.empty());
        when(authRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(existing));
        when(authRepository.save(existing)).thenReturn(existing);

        service.loginWithGoogle(ID_TOKEN);

        assertThat(existing.getPassword()).isNull();
        assertThat(existing.getTokenVersion()).isEqualTo(4);
    }

    @Test
    void loginWithGoogle_Should_SaveLinkBeforeIssuingTokens_When_LinkingExistingAccount() {
        User existing = user(null, true, false);
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenReturn(GOOGLE_ALICE);
        when(authRepository.findByGoogleSub(SUB)).thenReturn(Optional.empty());
        when(authRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(existing));
        when(authRepository.save(existing)).thenAnswer(invocation -> {
            assertThat(existing.getTokenVersion()).isEqualTo(1);
            return existing;
        });

        service.loginWithGoogle(ID_TOKEN);

        InOrder inOrder = inOrder(authRepository, authorizationService);
        inOrder.verify(authRepository).save(existing);
        inOrder.verify(authorizationService).issueTokens(EMAIL, MANAGER);
    }

    @Test
    void loginWithGoogle_Should_Throw_When_EmailLinkedToDifferentGoogleAccount() {
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenReturn(GOOGLE_ALICE);
        when(authRepository.findByGoogleSub(SUB)).thenReturn(Optional.empty());
        when(authRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(user("another-sub", true, false)));

        assertThatThrownBy(() -> service.loginWithGoogle(ID_TOKEN))
                .isInstanceOf(GoogleAuthenticationException.class);

        verify(authRepository, never()).save(any());
        verifyNoInteractions(authenticationService, authorizationService);
    }

    // MySQL's utf8mb4_0900_ai_ci collation is accent-insensitive, so the lookup can return a different address.
    @Test
    void loginWithGoogle_Should_NotLink_When_StoredEmailDiffersOnlyByAccent() {
        User lookalike = user(null, true, false);
        lookalike.setEmail("alicé@gmail.com");
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenReturn(GOOGLE_ALICE);
        when(authRepository.findByGoogleSub(SUB)).thenReturn(Optional.empty());
        when(authRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(lookalike));

        assertThatThrownBy(() -> service.loginWithGoogle(ID_TOKEN))
                .isInstanceOf(GoogleAuthenticationException.class);

        assertThat(lookalike.getGoogleSub()).isNull();
        assertThat(lookalike.getPassword()).isEqualTo("$2a$10$hash");
        verify(authRepository, never()).save(any());
        verifyNoInteractions(authenticationService, authorizationService);
    }

    @Test
    void loginWithGoogle_Should_NotLink_When_MatchingAccountDisabled() {
        User disabled = user(null, false, false);
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenReturn(GOOGLE_ALICE);
        when(authRepository.findByGoogleSub(SUB)).thenReturn(Optional.empty());
        when(authRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(disabled));

        assertThatThrownBy(() -> service.loginWithGoogle(ID_TOKEN))
                .isInstanceOf(GoogleAuthenticationException.class);

        assertThat(disabled.getGoogleSub()).isNull();
        verify(authRepository, never()).save(any());
        verifyNoInteractions(authenticationService, authorizationService);
    }

    // Google's email_verified is only authoritative for mailboxes Google hosts (Gmail or Google Workspace).
    @Test
    void loginWithGoogle_Should_NotLink_When_NonGmailEmailHasNoHostedDomain() {
        User existing = unlinkedAccount(OTHER_EMAIL, 3);
        whenGoogleReturnsUnlinked(new GoogleUser(SUB, OTHER_EMAIL, "Bob", "Jones", null), existing);

        assertThatThrownBy(() -> service.loginWithGoogle(ID_TOKEN))
                .isInstanceOf(GoogleAuthenticationException.class);

        assertUntouched(existing, 3);
    }

    @Test
    void loginWithGoogle_Should_NotLink_When_NonGmailEmailHasBlankHostedDomain() {
        User existing = unlinkedAccount(OTHER_EMAIL, 3);
        whenGoogleReturnsUnlinked(new GoogleUser(SUB, OTHER_EMAIL, "Bob", "Jones", " "), existing);

        assertThatThrownBy(() -> service.loginWithGoogle(ID_TOKEN))
                .isInstanceOf(GoogleAuthenticationException.class);

        assertUntouched(existing, 3);
    }

    @Test
    void loginWithGoogle_Should_Link_When_NonGmailEmailHasHostedDomain() {
        User existing = unlinkedAccount(OTHER_EMAIL, 3);
        whenGoogleReturnsUnlinked(new GoogleUser(SUB, OTHER_EMAIL, "Bob", "Jones", "bizflow.com"), existing);
        when(authRepository.save(existing)).thenReturn(existing);

        service.loginWithGoogle(ID_TOKEN);

        assertThat(existing.getGoogleSub()).isEqualTo(SUB);
        assertThat(existing.getTokenVersion()).isEqualTo(4);
    }

    @Test
    void loginWithGoogle_Should_Link_When_GmailDomainIsUpperCase() {
        String upperGmail = "bob@GMAIL.com";
        User existing = unlinkedAccount(upperGmail, 0);
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenReturn(new GoogleUser(SUB, upperGmail, "Bob", "Jones", null));
        when(authRepository.findByGoogleSub(SUB)).thenReturn(Optional.empty());
        when(authRepository.findByEmailIgnoreCase(upperGmail)).thenReturn(Optional.of(existing));
        when(authRepository.save(existing)).thenReturn(existing);

        service.loginWithGoogle(ID_TOKEN);

        assertThat(existing.getGoogleSub()).isEqualTo(SUB);
    }

    // ------------------------------------------------------------------
    // first Google sign-in, no BizFlow account yet
    // ------------------------------------------------------------------

    @Test
    void loginWithGoogle_Should_RegisterAccount_When_NewNonGmailEmailHasNoHostedDomain() {
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenReturn(new GoogleUser(SUB, OTHER_EMAIL, "Bob", "Jones", null));
        when(authRepository.findByGoogleSub(SUB)).thenReturn(Optional.empty());
        when(authRepository.findByEmailIgnoreCase(OTHER_EMAIL)).thenReturn(Optional.empty());
        when(authenticationService.registerUser(any(User.class), eq("Bob"), eq("Jones")))
                .thenAnswer(invocation -> withDefaultRole(invocation.getArgument(0)));

        service.loginWithGoogle(ID_TOKEN);

        verify(authenticationService).registerUser(any(User.class), eq("Bob"), eq("Jones"));
    }

    @Test
    void loginWithGoogle_Should_RegisterPasswordlessUser_When_NoAccountExists() {
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenReturn(GOOGLE_ALICE);
        when(authRepository.findByGoogleSub(SUB)).thenReturn(Optional.empty());
        when(authRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.empty());
        when(authenticationService.registerUser(any(User.class), eq("Alice"), eq("Smith")))
                .thenAnswer(invocation -> withDefaultRole(invocation.getArgument(0)));
        when(authorizationService.issueTokens(EMAIL, MANAGER)).thenReturn(TOKENS);

        AuthTokenResponse response = service.loginWithGoogle(ID_TOKEN);

        assertThat(response).isEqualTo(TOKENS);
        ArgumentCaptor<User> registered = ArgumentCaptor.forClass(User.class);
        verify(authenticationService).registerUser(registered.capture(), eq("Alice"), eq("Smith"));
        assertThat(registered.getValue().getEmail()).isEqualTo(EMAIL);
        assertThat(registered.getValue().getGoogleSub()).isEqualTo(SUB);
        assertThat(registered.getValue().getPassword()).isNull();
        assertThat(registered.getValue().getEnabled()).isTrue();
        assertThat(registered.getValue().getAccountLocked()).isFalse();
    }

    @Test
    void loginWithGoogle_Should_UseEmailNameAndBlankLastName_When_GoogleHasNoNames() {
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenReturn(new GoogleUser(SUB, EMAIL, null, " ", null));
        when(authRepository.findByGoogleSub(SUB)).thenReturn(Optional.empty());
        when(authRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.empty());
        when(authenticationService.registerUser(any(User.class), any(), any()))
                .thenAnswer(invocation -> withDefaultRole(invocation.getArgument(0)));

        service.loginWithGoogle(ID_TOKEN);

        verify(authenticationService).registerUser(any(User.class), eq("alice"), eq(""));
    }

    @Test
    void loginWithGoogle_Should_TruncateNames_When_LongerThanStaffColumns() {
        String longName = "A".repeat(150);
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenReturn(new GoogleUser(SUB, EMAIL, longName, longName, null));
        when(authRepository.findByGoogleSub(SUB)).thenReturn(Optional.empty());
        when(authRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.empty());
        when(authenticationService.registerUser(any(User.class), any(), any()))
                .thenAnswer(invocation -> withDefaultRole(invocation.getArgument(0)));

        service.loginWithGoogle(ID_TOKEN);

        verify(authenticationService).registerUser(any(User.class), eq("A".repeat(100)), eq("A".repeat(100)));
    }

    // ------------------------------------------------------------------
    // two first sign-ins racing each other
    // ------------------------------------------------------------------

    @Test
    void loginWithGoogle_Should_RetryOnceAndFindAccount_When_ConcurrentSignInCreatedItFirst() {
        User createdByOtherRequest = user(SUB, true, false);
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenReturn(GOOGLE_ALICE);
        when(authRepository.findByGoogleSub(SUB))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(createdByOtherRequest));
        when(authRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.empty());
        when(authenticationService.registerUser(any(User.class), any(), any()))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry for key 'uq_users_google_sub'"));
        when(authorizationService.issueTokens(EMAIL, MANAGER)).thenReturn(TOKENS);

        AuthTokenResponse response = service.loginWithGoogle(ID_TOKEN);

        assertThat(response).isEqualTo(TOKENS);
        verify(googleIdTokenVerifier, times(1)).verify(ID_TOKEN);
        verify(transactionManager).rollback(any());
        verify(transactionManager).commit(any());
    }

    @Test
    void loginWithGoogle_Should_Throw_When_RetryAlsoViolatesConstraint() {
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenReturn(GOOGLE_ALICE);
        when(authRepository.findByGoogleSub(SUB)).thenReturn(Optional.empty());
        when(authRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.empty());
        when(authenticationService.registerUser(any(User.class), any(), any()))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry"));

        assertThatThrownBy(() -> service.loginWithGoogle(ID_TOKEN))
                .isInstanceOf(GoogleAuthenticationException.class)
                .hasCauseInstanceOf(DataIntegrityViolationException.class);

        verify(authenticationService, times(2)).registerUser(any(User.class), any(), any());
        verifyNoInteractions(authorizationService);
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    private static User unlinkedAccount(String email, int tokenVersion) {
        User existing = user(null, true, false);
        existing.setEmail(email);
        existing.setTokenVersion(tokenVersion);
        return existing;
    }

    private void whenGoogleReturnsUnlinked(GoogleUser googleUser, User existing) {
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenReturn(googleUser);
        when(authRepository.findByGoogleSub(googleUser.sub())).thenReturn(Optional.empty());
        when(authRepository.findByEmailIgnoreCase(googleUser.email())).thenReturn(Optional.of(existing));
    }

    private void assertUntouched(User existing, int tokenVersion) {
        assertThat(existing.getGoogleSub()).isNull();
        assertThat(existing.getPassword()).isEqualTo("$2a$10$hash");
        assertThat(existing.getTokenVersion()).isEqualTo(tokenVersion);
        verify(authRepository, never()).save(any());
        verifyNoInteractions(authenticationService, authorizationService);
    }

    private static User user(String googleSub, boolean enabled, boolean locked) {
        return User.builder()
                .id(10L)
                .email(EMAIL)
                .password("$2a$10$hash")
                .googleSub(googleSub)
                .enabled(enabled)
                .accountLocked(locked)
                .roles(new HashSet<>(Set.of(new Role(1L, RoleName.ROLE_BUSINESS_MANAGER))))
                .build();
    }

    // What the real registerUser does to the user it saves
    private static User withDefaultRole(User user) {
        user.getRoles().add(new Role(1L, RoleName.ROLE_BUSINESS_MANAGER));
        return user;
    }
}
