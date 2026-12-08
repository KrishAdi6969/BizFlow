package com.bizflow.bizflow.dto;

import jakarta.validation.Validation;
import jakarta.validation.constraints.Pattern;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordPolicyTest {

    @Test
    void signupAndResetReportTheSamePasswordPatternViolation() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            for (Class<?> request : new Class<?>[]{EmailAndPasswordSignUp.class, ResetPasswordRequest.class}) {
                assertThat(validator.validateValue(request, "password", "weakPassword"))
                        .singleElement()
                        .satisfies(violation -> {
                            assertThat(violation.getPropertyPath().toString()).isEqualTo("password");
                            assertThat(violation.getMessage()).isEqualTo(PasswordPolicy.MESSAGE);
                            assertThat(violation.getConstraintDescriptor().getAnnotation()).isInstanceOf(Pattern.class);
                        });
                assertThat(validator.validateValue(request, "password", "ValidPassword1!")).isEmpty();
            }
        }
    }
}
