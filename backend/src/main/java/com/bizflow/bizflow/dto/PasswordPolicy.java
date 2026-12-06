package com.bizflow.bizflow.dto;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.Pattern;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Password rules shared by sign-up and password reset so both enforce the same policy.
 * 72 is BCrypt's input limit; anything longer would be silently truncated.
 */
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.ANNOTATION_TYPE, ElementType.TYPE_USE})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = {})
@Pattern(regexp = PasswordPolicy.PATTERN, message = PasswordPolicy.MESSAGE)
@interface PasswordPolicy {

    String PATTERN = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,72}$";
    String MESSAGE =
            "Password must be 8-72 characters and include an uppercase letter, a lowercase letter, a number and a special character";

    String message() default MESSAGE;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
