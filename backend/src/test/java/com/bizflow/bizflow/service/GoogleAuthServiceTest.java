package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.AuthTokenResponse;
import com.bizflow.bizflow.entity.auth.Role;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.enums.RoleName;
import com.bizflow.bizflow.exception.GoogleAuthenticationException;
import com.bizflow.bizflow.repository.AuthRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GoogleAuthServiceTest {

    private static final String ID_TOKEN = "google.id.token";
    private static final String SUB = "112233445566778899";
    private static final String EMAIL = "alice@gmail.com";
    private static final GoogleUser GOOGLE_ALICE = new GoogleUser(SUB, EMAIL, "Alice", "Smith");
    private static final Set<RoleName> MANAGER = Set.of(RoleName.ROLE_BUSINESS_MANAGER);
    private static final AuthTokenResponse TOKENS =
            new AuthTokenResponse("access", "refresh", "Bearer", 900, 20L, MANAGER);

    @Mock private GoogleIdTokenVerifier googleIdTokenVerifier;
    @Mock private AuthRepository authRepository;
    @Mock private AuthenticationService authenticationService;
    @Mock private AuthorizationService authorizationService;

    private GoogleAuthService service;

    @BeforeEach
    void setUp() {
        service = new GoogleAuthService(googleIdTokenVerifier, authRepository, authenticationService, authorizationService);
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
    void loginWithGoogle_Should_Throw_When_IdTokenInvalid() {
        when(googleIdTokenVerifier.verify(ID_TOKEN)).thenThrow(new GoogleAuthenticationException("bad token"));

        assertThatThrownBy(() -> service.loginWithGoogle(ID_TOKEN))
                .isInstanceOf(GoogleAuthenticationException.class);

        verifyNoInteractions(authRepository, authenticationService, authorizationService);
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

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
}
