package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.AuthTokenResponse;
import com.bizflow.bizflow.dto.EmailAndPasswordLogin;
import com.bizflow.bizflow.dto.EmailAndPasswordSignUp;
import com.bizflow.bizflow.dto.GoogleLoginRequest;
import com.bizflow.bizflow.dto.SignUpResponse;
import com.bizflow.bizflow.response.ErrorResponse;
import com.bizflow.bizflow.service.authentication.AuthenticationService;
import com.bizflow.bizflow.service.authentication.AuthorizationService;
import com.bizflow.bizflow.service.authentication.GoogleAuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@SecurityRequirements // Public endpoints: overrides the global bearerAuth requirement in OpenApiConfig
@Tag(name = "Authentication", description = "Public endpoints. Rate limited per client IP (429 when exceeded).")
public class AuthController {
    private AuthenticationService authenticationService;
    private AuthorizationService authorizationService;
    private GoogleAuthService googleAuthService;

    @Autowired
    public AuthController(AuthenticationService authenticationService,
                          AuthorizationService authorizationService,
                          GoogleAuthService googleAuthService) {
        this.authenticationService = authenticationService;
        this.authorizationService = authorizationService;
        this.googleAuthService = googleAuthService;
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a new account", description = "Roles required: none. New users get ROLE_BUSINESS_MANAGER.")
    @ApiResponse(responseCode = "201", description = "Account created")
    @ApiResponse(responseCode = "400", description = "Invalid input; `errors` holds field-level messages",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Email already registered",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "429", description = "Too many requests",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public SignUpResponse basicSignUp(@Valid @RequestBody EmailAndPasswordSignUp userSignUp) {
        return authenticationService.createUser(userSignUp);
    }

    @PostMapping("/login")
    @Operation(summary = "Log in", description = "Roles required: none.")
    @ApiResponse(responseCode = "200", description = "Authenticated")
    @ApiResponse(responseCode = "400", description = "Invalid input",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "401", description = "Invalid email or password",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "429", description = "Too many requests",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public AuthTokenResponse login(@Valid @RequestBody EmailAndPasswordLogin userLogin) {
        return authorizationService.login(userLogin);
    }

    @PostMapping("/google")
    @Operation(summary = "Sign in with Google",
            description = "Roles required: none. Send the ID token from Google Sign-In on the device. "
                    + "Signs in the linked account, links an existing account with the same verified email, "
                    + "or creates a new account (ROLE_BUSINESS_MANAGER, no password) on first sign-in.")
    @ApiResponse(responseCode = "200", description = "Authenticated")
    @ApiResponse(responseCode = "400", description = "Invalid input",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "401", description = "Google sign-in failed (invalid token or account cannot sign in)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "429", description = "Too many requests",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public AuthTokenResponse googleLogin(@Valid @RequestBody GoogleLoginRequest googleLogin) {
        return googleAuthService.loginWithGoogle(googleLogin.idToken());
    }
}
