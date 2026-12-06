package com.bizflow.bizflow.config;

import com.bizflow.bizflow.controller.PasswordResetController;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.service.authentication.AuthenticationService;
import com.bizflow.bizflow.service.authentication.JwtService;
import com.bizflow.bizflow.service.passwordreset.PasswordResetService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Runs the password reset endpoints through the real security filter chain:
 * they must be reachable without a token and be rate limited like the other auth endpoints.
 */
@WebMvcTest(controllers = PasswordResetController.class)
@Import({SecurityConfig.class, JwtService.class, RestSecurityErrorHandler.class})
@TestPropertySource(properties = {"app.rate-limit.auth.max-requests=3", "app.rate-limit.auth.window-seconds=60"})
class PasswordResetSecurityTest {

    @Autowired private MockMvc mvc;

    @MockitoBean private PasswordResetService passwordResetService;
    @MockitoBean private AuthenticationService authenticationService;
    @MockitoBean private AuthRepository authRepository;

    @Test
    void forgot_Should_BePublic() throws Exception {
        mvc.perform(forgot("10.0.0.1")).andExpect(status().isAccepted());
    }

    @Test
    void reset_Should_BePublic() throws Exception {
        mvc.perform(post("/api/v1/auth/password/reset").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"alice@bizflow.com\",\"otp\":\"042817\",\"password\":\"N3w-Passw0rd!\",\"confirmPassword\":\"N3w-Passw0rd!\"}")
                        .with(clientIp("10.0.0.2")))
                .andExpect(status().isOk());
    }

    @Test
    void forgot_Should_Return429_AfterThresholdReached() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(forgot("10.0.0.3")).andExpect(status().isAccepted());
        }
        mvc.perform(forgot("10.0.0.3"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value(429));
    }

    @Test
    void reset_Should_Return429_AfterThresholdReached() throws Exception {
        MockHttpServletRequestBuilder[] attempts = new MockHttpServletRequestBuilder[4];
        for (int i = 0; i < attempts.length; i++) {
            attempts[i] = post("/api/v1/auth/password/reset").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"email\":\"alice@bizflow.com\",\"otp\":\"00000" + i + "\",\"password\":\"N3w-Passw0rd!\",\"confirmPassword\":\"N3w-Passw0rd!\"}")
                    .with(clientIp("10.0.0.4"));
        }
        for (int i = 0; i < 3; i++) {
            mvc.perform(attempts[i]).andExpect(status().isOk());
        }
        mvc.perform(attempts[3]).andExpect(status().isTooManyRequests());
    }

    private static MockHttpServletRequestBuilder forgot(String ip) {
        return post("/api/v1/auth/password/forgot").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"alice@bizflow.com\"}")
                .with(clientIp(ip));
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor clientIp(String ip) {
        return request -> {
            request.setRemoteAddr(ip);
            return request;
        };
    }
}
