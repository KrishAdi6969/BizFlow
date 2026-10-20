package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.EmailAndPasswordLogin;
import com.bizflow.bizflow.repository.AuthRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthorizationServiceTest {

    private static final String EMAIL = "alice@bizflow.com";
    private static final String RAW_PASSWORD = "Passw0rd!";
    private static final String TOKEN = "header.payload.signature";
    private static final Long BUSINESS_ID = 20L;
    private static final EmailAndPasswordLogin loginDetails = new EmailAndPasswordLogin(EMAIL, RAW_PASSWORD);

    @Mock private AuthenticationManager authenticationManager;
    @Mock private JwtService jwtService;
    @Mock private AuthRepository authRepository;

    private AuthorizationService service;


    @BeforeEach
    void setUp() {
        service = new AuthorizationService(authenticationManager, jwtService, authRepository);
    }

    // ------------------------------------------------------------------
    // login
    // ------------------------------------------------------------------

    @Test
    void login_Should_Pass_When_CredentialsAreValid() {
        Authentication authenticated = UsernamePasswordAuthenticationToken.authenticated(EMAIL, null, List.of());
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authenticated);
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        when(jwtService.generateToken(EMAIL, BUSINESS_ID)).thenReturn(TOKEN);

        String token = service.login(loginDetails);

        assertThat(token).isEqualTo(TOKEN);

        // check the manager was given the email and raw password the user typed
        ArgumentCaptor<Authentication> captor = ArgumentCaptor.forClass(Authentication.class);
        verify(authenticationManager).authenticate(captor.capture());
        assertThat(captor.getValue().getPrincipal()).isEqualTo(EMAIL);
        assertThat(captor.getValue().getCredentials()).isEqualTo(RAW_PASSWORD);
    }

    @Test
    void login_Should_Throw_Error_When_CredentialsAreWrong() {
        when(authenticationManager.authenticate(any(Authentication.class)))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThatThrownBy(() -> service.login(loginDetails))
                .isInstanceOf(BadCredentialsException.class);

        verifyNoInteractions(authRepository, jwtService);
    }

    @Test
    void login_Should_Throw_Error_When_AuthenticationIsNotMarkedAuthenticated() {
        // the 2-argument constructor creates an UNauthenticated token
        Authentication unauthenticated = new UsernamePasswordAuthenticationToken(EMAIL, RAW_PASSWORD);
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(unauthenticated);

        assertThatThrownBy(() -> service.login(loginDetails))
                .isInstanceOf(InternalAuthenticationServiceException.class);

        verifyNoInteractions(jwtService);
    }

}