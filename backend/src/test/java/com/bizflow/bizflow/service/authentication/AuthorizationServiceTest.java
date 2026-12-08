package com.bizflow.bizflow.service.authentication;

import com.bizflow.bizflow.dto.AuthTokenResponse;
import com.bizflow.bizflow.dto.EmailAndPasswordLogin;
import com.bizflow.bizflow.enums.RoleName;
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
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthorizationServiceTest {

    private static final String EMAIL = "alice@bizflow.com";
    private static final String RAW_PASSWORD = "Passw0rd!";
    private static final String ACCESS_TOKEN = "access.payload.signature";
    private static final String REFRESH_TOKEN = "refresh.payload.signature";
    private static final Long BUSINESS_ID = 20L;
    private static final int TOKEN_VERSION = 3;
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
    void login_Should_ReturnAccessAndRefreshTokens_When_CredentialsAreValid() {
        Authentication authenticated = UsernamePasswordAuthenticationToken.authenticated(EMAIL, null,
                List.of(new SimpleGrantedAuthority("ROLE_BUSINESS_MANAGER")));
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authenticated);
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        when(authRepository.findTokenVersionByEmail(EMAIL)).thenReturn(Optional.of(TOKEN_VERSION));
        when(jwtService.generateAccessToken(EMAIL, BUSINESS_ID, List.of("ROLE_BUSINESS_MANAGER"), TOKEN_VERSION)).thenReturn(ACCESS_TOKEN);
        when(jwtService.generateRefreshToken(EMAIL, BUSINESS_ID, TOKEN_VERSION)).thenReturn(REFRESH_TOKEN);
        when(jwtService.getAccessTokenTtl()).thenReturn(Duration.ofMinutes(15));

        AuthTokenResponse response = service.login(loginDetails);

        assertThat(response.accessToken()).isEqualTo(ACCESS_TOKEN);
        assertThat(response.refreshToken()).isEqualTo(REFRESH_TOKEN);
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(900);
        assertThat(response.businessId()).isEqualTo(BUSINESS_ID);
        assertThat(response.roles()).containsExactly(RoleName.ROLE_BUSINESS_MANAGER);

        // check the manager was given the email and raw password the user typed
        ArgumentCaptor<Authentication> captor = ArgumentCaptor.forClass(Authentication.class);
        verify(authenticationManager).authenticate(captor.capture());
        assertThat(captor.getValue().getPrincipal()).isEqualTo(EMAIL);
        assertThat(captor.getValue().getCredentials()).isEqualTo(RAW_PASSWORD);
    }

    @Test
    void login_Should_IgnoreUnknownAuthorities() {
        Authentication authenticated = UsernamePasswordAuthenticationToken.authenticated(EMAIL, null,
                List.of(new SimpleGrantedAuthority("FACTOR_PASSWORD"), new SimpleGrantedAuthority("ROLE_INVENTORY_MANAGER")));
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authenticated);
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        when(authRepository.findTokenVersionByEmail(EMAIL)).thenReturn(Optional.of(TOKEN_VERSION));
        when(jwtService.getAccessTokenTtl()).thenReturn(Duration.ofMinutes(15));

        AuthTokenResponse response = service.login(loginDetails);

        assertThat(response.roles()).containsExactly(RoleName.ROLE_INVENTORY_MANAGER);
        verify(jwtService).generateAccessToken(EMAIL, BUSINESS_ID, List.of("ROLE_INVENTORY_MANAGER"), TOKEN_VERSION);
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

    // ------------------------------------------------------------------
    // issueTokens
    // ------------------------------------------------------------------

    @Test
    void issueTokens_Should_ReturnTokensWithGivenRoles_When_UserIsActive() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        when(authRepository.findTokenVersionByEmail(EMAIL)).thenReturn(Optional.of(TOKEN_VERSION));
        when(jwtService.generateAccessToken(EMAIL, BUSINESS_ID, List.of("ROLE_BUSINESS_MANAGER"), TOKEN_VERSION)).thenReturn(ACCESS_TOKEN);
        when(jwtService.generateRefreshToken(EMAIL, BUSINESS_ID, TOKEN_VERSION)).thenReturn(REFRESH_TOKEN);
        when(jwtService.getAccessTokenTtl()).thenReturn(Duration.ofMinutes(15));

        AuthTokenResponse response = service.issueTokens(EMAIL, Set.of(RoleName.ROLE_BUSINESS_MANAGER));

        assertThat(response).isEqualTo(new AuthTokenResponse(ACCESS_TOKEN, REFRESH_TOKEN, "Bearer", 900,
                BUSINESS_ID, Set.of(RoleName.ROLE_BUSINESS_MANAGER)));
        verifyNoInteractions(authenticationManager);
    }

    @Test
    void issueTokens_Should_Throw_When_UserIsNoLongerActive() {
        when(authRepository.findTokenVersionByEmail(EMAIL)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.issueTokens(EMAIL, Set.of(RoleName.ROLE_BUSINESS_MANAGER)))
                .isInstanceOf(InternalAuthenticationServiceException.class);

        verifyNoInteractions(jwtService);
    }
}
