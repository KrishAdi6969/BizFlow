package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.ResetPasswordRequest;
import com.bizflow.bizflow.exception.handler.BizFlowExceptionHandler;
import com.bizflow.bizflow.service.passwordreset.PasswordResetService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PasswordResetControllerTest {

    private static final String FORGOT_URL = "/api/v1/auth/password/forgot";
    private static final String RESET_URL = "/api/v1/auth/password/reset";

    private PasswordResetService passwordResetService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        passwordResetService = mock(PasswordResetService.class);
        mvc = MockMvcBuilders.standaloneSetup(new PasswordResetController(passwordResetService))
                .setControllerAdvice(new BizFlowExceptionHandler())
                .build();
    }

    // ------------------------------------------------------------------
    // forgot
    // ------------------------------------------------------------------

    @Test
    void forgot_Should_Return202WithGenericMessage() throws Exception {
        mvc.perform(json(FORGOT_URL, "{\"email\":\"alice@bizflow.com\"}"))
                .andExpect(status().isAccepted())
                .andExpect(content().string(PasswordResetController.FORGOT_PASSWORD_MESSAGE));

        verify(passwordResetService).requestReset("alice@bizflow.com");
    }

    @Test
    void forgot_Should_ReturnIdenticalResponse_ForRegisteredAndUnregisteredEmails() throws Exception {
        // the service decides silently; the controller must not vary its answer
        String registered = mvc.perform(json(FORGOT_URL, "{\"email\":\"alice@bizflow.com\"}"))
                .andReturn().getResponse().getContentAsString();
        String unregistered = mvc.perform(json(FORGOT_URL, "{\"email\":\"nobody@bizflow.com\"}"))
                .andReturn().getResponse().getContentAsString();

        assertThat(unregistered).isEqualTo(registered);
    }

    @Test
    void forgot_Should_Return400_When_EmailInvalid() throws Exception {
        mvc.perform(json(FORGOT_URL, "{\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").value("Invalid email pattern"));

        verifyNoInteractions(passwordResetService);
    }

    @Test
    void forgot_Should_Return400_When_EmailMissing() throws Exception {
        mvc.perform(json(FORGOT_URL, "{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists());

        verifyNoInteractions(passwordResetService);
    }

    // ------------------------------------------------------------------
    // reset
    // ------------------------------------------------------------------

    @Test
    void reset_Should_Return200_When_EmailOtpAndPasswordValid() throws Exception {
        mvc.perform(json(RESET_URL, resetBody("042817", "N3w-Passw0rd!")))
                .andExpect(status().isOk())
                .andExpect(content().string(PasswordResetController.PASSWORD_RESET_MESSAGE));

        verify(passwordResetService).resetPassword(new ResetPasswordRequest("alice@bizflow.com", "042817", "N3w-Passw0rd!", "N3w-Passw0rd!"));
    }

    @Test
    void reset_Should_Return400WithFieldError_When_PasswordWeak() throws Exception {
        mvc.perform(json(RESET_URL, resetBody("042817", "password")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").value(containsString("8-72 characters")));

        verifyNoInteractions(passwordResetService);
    }

    @Test
    void reset_Should_Return400WithFieldError_When_OtpNotSixDigits() throws Exception {
        for (String otp : new String[]{"12345", "1234567", "12a456"}) {
            mvc.perform(json(RESET_URL, resetBody(otp, "N3w-Passw0rd!")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.otp").value("Reset code must be 6 digits"));
        }

        verifyNoInteractions(passwordResetService);
    }

    @Test
    void reset_Should_Return400WithFieldError_When_PasswordsDoNotMatch() throws Exception {
        mvc.perform(json(RESET_URL, resetBody("042817", "N3w-Passw0rd!", "Different-Passw0rd!")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.passwordConfirmed").value("Passwords do not match"));

        verifyNoInteractions(passwordResetService);
    }

    @Test
    void reset_Should_Return400_When_FieldsMissing() throws Exception {
        mvc.perform(json(RESET_URL, "{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.otp").exists())
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.confirmPassword").exists());

        verifyNoInteractions(passwordResetService);
    }

    @Test
    void reset_Should_Return400WithClearMessage_When_OtpWrongOrExpired() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "The reset code is incorrect or has expired."))
                .when(passwordResetService).resetPassword(any(ResetPasswordRequest.class));

        mvc.perform(json(RESET_URL, resetBody("999999", "N3w-Passw0rd!")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("The reset code is incorrect or has expired."));
    }

    private static String resetBody(String otp, String password) {
        return resetBody(otp, password, password);
    }

    private static String resetBody(String otp, String password, String confirmPassword) {
        return "{\"email\":\"alice@bizflow.com\",\"otp\":\"%s\",\"password\":\"%s\",\"confirmPassword\":\"%s\"}"
                .formatted(otp, password, confirmPassword);
    }

    private static MockHttpServletRequestBuilder json(String url, String body) {
        return post(url).contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
