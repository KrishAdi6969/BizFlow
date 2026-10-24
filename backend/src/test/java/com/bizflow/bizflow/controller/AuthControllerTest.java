package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.AuthTokenResponse;
import com.bizflow.bizflow.dto.SignUpResponse;
import com.bizflow.bizflow.entity.auth.RoleName;
import com.bizflow.bizflow.exception.handler.BizFlowExceptionHandler;
import com.bizflow.bizflow.service.AuthenticationService;
import com.bizflow.bizflow.service.AuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthControllerTest {
    private static final String EMAIL = "alice@bizflow.com";
    private static final String VALID_SIGNUP = """
            {"firstName":"Alice","lastName":"Smith","email":"alice@bizflow.com",
             "password":"Passw0rd!","confirmPassword":"Passw0rd!"}
            """;

    private AuthenticationService authenticationService;
    private AuthorizationService authorizationService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        authenticationService = mock(AuthenticationService.class);
        authorizationService = mock(AuthorizationService.class);
        mvc = MockMvcBuilders.standaloneSetup(new AuthController(authenticationService, authorizationService))
                .setControllerAdvice(new BizFlowExceptionHandler())
                .build();
    }

    // ------------------------------------------------------------------
    // signup
    // ------------------------------------------------------------------

    @Test
    void signup_Should_Return201_When_InputIsValid() throws Exception {
        when(authenticationService.createUser(any()))
                .thenReturn(new SignUpResponse(1L, EMAIL, Set.of(RoleName.ROLE_BUSINESS_MANAGER)));

        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content(VALID_SIGNUP))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.roles[0]").value("ROLE_BUSINESS_MANAGER"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void signup_Should_Return409_When_EmailExists() throws Exception {
        when(authenticationService.createUser(any()))
                .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "An account with these details already exists"));

        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content(VALID_SIGNUP))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409))
                .andExpect(jsonPath("$.message").value(not(containsString(EMAIL))));
    }

    @Test
    void signup_Should_Return400WithFieldErrors_When_EmailInvalidAndPasswordWeak() throws Exception {
        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content("""
                        {"firstName":"Alice","lastName":"Smith","email":"not-an-email",
                         "password":"weak","confirmPassword":"weak"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.errors.email").value("Invalid email pattern"))
                .andExpect(jsonPath("$.errors.password").value(containsString("8-72 characters")));
        verifyNoInteractions(authenticationService);
    }

    @Test
    void signup_Should_Return400_When_PasswordsDoNotMatch() throws Exception {
        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content("""
                        {"firstName":"Alice","lastName":"Smith","email":"alice@bizflow.com",
                         "password":"Passw0rd!","confirmPassword":"Different1!"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.passwordConfirmed").value("Passwords do not match"));
        verifyNoInteractions(authenticationService);
    }

    @Test
    void signup_Should_Return400_When_RequiredFieldsMissing() throws Exception {
        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.firstName").exists())
                .andExpect(jsonPath("$.errors.lastName").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.confirmPassword").exists());
    }

    @Test
    void signup_Should_Return400_When_BodyIsMalformed() throws Exception {
        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    // ------------------------------------------------------------------
    // login
    // ------------------------------------------------------------------

    @Test
    void login_Should_Return200WithTokens_When_CredentialsValid() throws Exception {
        when(authorizationService.login(any())).thenReturn(new AuthTokenResponse(
                "access", "refresh", "Bearer", 900, 20L, Set.of(RoleName.ROLE_BUSINESS_MANAGER)));

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"alice@bizflow.com\",\"password\":\"Passw0rd!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access"))
                .andExpect(jsonPath("$.refreshToken").value("refresh"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.businessId").value(20));
    }

    @Test
    void login_Should_Return401WithGenericMessage_When_CredentialsWrong() throws Exception {
        when(authorizationService.login(any())).thenThrow(new BadCredentialsException("Bad credentials"));

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"alice@bizflow.com\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void login_Should_Return401WithSameMessage_When_AccountLocked() throws Exception {
        when(authorizationService.login(any())).thenThrow(new LockedException("User account is locked"));

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"alice@bizflow.com\",\"password\":\"Passw0rd!\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void login_Should_Return400_When_EmailInvalid() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"bad\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
        verifyNoInteractions(authorizationService);
    }
}
