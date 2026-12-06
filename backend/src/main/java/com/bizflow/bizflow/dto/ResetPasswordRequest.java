package com.bizflow.bizflow.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Objects;

/** Body of the reset call: the account email, the emailed code and the new password, entered twice (same rules as sign-up). */
public record ResetPasswordRequest(
        @NotBlank(message = "Email can not be empty")
        @Size(max = 255, message = "Email must be at most 255 characters")
        @Pattern(regexp = "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$", message = "Invalid email pattern")
        String email,

        @NotBlank(message = "Reset code can not be empty")
        @Pattern(regexp = "^\\d{6}$", message = "Reset code must be 6 digits")
        String otp,

        @NotBlank(message = "Password can not be empty")
        @PasswordPolicy
        @Schema(pattern = PasswordPolicy.PATTERN)
        String password,

        @NotBlank(message = "Password can not be empty")
        String confirmPassword
) {
    @JsonIgnore
    @AssertTrue(message = "Passwords do not match")
    public boolean isPasswordConfirmed() {
        return confirmPassword == null || Objects.equals(password, confirmPassword);
    }
}
