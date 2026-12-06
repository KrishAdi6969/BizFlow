package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.ForgotPasswordRequest;
import com.bizflow.bizflow.dto.ResetPasswordRequest;
import com.bizflow.bizflow.response.ErrorResponse;
import com.bizflow.bizflow.service.passwordreset.PasswordResetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth/password")
@Tag(name = "Authentication", description = "Public endpoints. Rate limited per client IP (429 when exceeded).")
public class PasswordResetController {

    static final String FORGOT_PASSWORD_MESSAGE = "If an account exists for this email, a password reset code has been sent.";
    static final String PASSWORD_RESET_MESSAGE = "Your password has been reset. Please log in with your new password.";

    private final PasswordResetService passwordResetService;

    public PasswordResetController(PasswordResetService passwordResetService) {
        this.passwordResetService = passwordResetService;
    }

    @PostMapping("/forgot")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Request a password reset code",
            description = "Roles required: none. Emails a single-use 6-digit reset code if an active account has this email. "
                    + "The response is identical whether or not the account exists.")
    @ApiResponse(responseCode = "202", description = "Request accepted")
    @ApiResponse(responseCode = "400", description = "Invalid email; `errors` holds field-level messages",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "429", description = "Too many requests",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public String forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        passwordResetService.requestReset(request.email());
        return FORGOT_PASSWORD_MESSAGE;
    }

    @PostMapping("/reset")
    @Operation(summary = "Reset the password with the emailed code",
            description = "The code is single-use, expires (10 minutes by default) and stops "
                    + "working after 5 wrong attempts; a new code replaces any earlier one. "
                    + "On success the old password and all previously issued access/refresh tokens stop working.")
    @ApiResponse(responseCode = "200", description = "Password updated")
    @ApiResponse(responseCode = "400", description = """
            Weak password (`errors` holds field-level messages), or the email/code is wrong, or the code expired, was used or was locked out""",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "429", description = "Too many requests",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public String resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwordResetService.resetPassword(request);
        return PASSWORD_RESET_MESSAGE;
    }
}
