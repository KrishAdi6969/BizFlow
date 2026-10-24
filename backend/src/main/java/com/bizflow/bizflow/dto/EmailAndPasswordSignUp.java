package com.bizflow.bizflow.dto;


import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Objects;

public record EmailAndPasswordSignUp(

        @NotBlank(message = "FirstName can not be empty")
        @Size(max = 100, message = "FirstName must be at most 100 characters")
        String firstName,

        @NotBlank(message = "LastName can not be empty")
        @Size(max = 100, message = "LastName must be at most 100 characters")
        String lastName,

        @NotNull(message = "Email can not be null")
        @Size(max = 255, message = "Email must be at most 255 characters")
        @Pattern(regexp = "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$", message = "Invalid email pattern")
        String email,

        @NotBlank(message = "Password can not be empty")
        @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,72}$",
                message = "Password must be 8-72 characters and include an uppercase letter, a lowercase letter, a number and a special character")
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
