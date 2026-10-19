package com.bizflow.bizflow.dto;


import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record EmailAndPasswordSignUp(

        @NotBlank(message = "FirstName can not be empty")
        String firstName,

        @NotBlank(message = "LastName can not be empty")
        String lastName,

        @NotNull(message = "Email can not be null")
        @Pattern(regexp = "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$", message = "Invalid email pattern")
        String email,

        @NotBlank(message = "Password can not be empty")
        String password,

        @NotBlank(message = "Password can not be empty")
        String confirmPassword
) {}
