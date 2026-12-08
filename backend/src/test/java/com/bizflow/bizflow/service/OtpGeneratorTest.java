package com.bizflow.bizflow.service;

import com.bizflow.bizflow.utils.OtpGenerator;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class OtpGeneratorTest {

    private final OtpGenerator generator = new OtpGenerator();

    @Test
    void generate_Should_ReturnSixDigits() {
        for (int i = 0; i < 1_000; i++) {
            assertThat(generator.generate()).matches("\\d{6}");
        }
    }

    @Test
    void generate_Should_KeepLeadingZeros() {
        // ~10% of codes start with 0; across 1,000 codes at least one should, and keep all 6 digits
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 1_000; i++) {
            codes.add(generator.generate());
        }
        assertThat(codes).anyMatch(code -> code.startsWith("0"));
    }

    @Test
    void generate_Should_VaryBetweenCalls() {
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 100; i++) {
            codes.add(generator.generate());
        }
        assertThat(codes.size()).isGreaterThan(90);
    }
}
