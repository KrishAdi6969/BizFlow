package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.enums.StockTransactionType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class StockHistoryEntryTest {
    private static final Instant CREATED_AT = Instant.parse("2026-10-06T14:00:00Z");

    @Test
    void recordedByIsTheStaffMembersFullName() {
        assertThat(entry(" Jane ", "Doe ", "jane@example.com").recordedBy()).isEqualTo("Jane Doe");
    }

    @Test
    void recordedByFallsBackToEmailWithoutAStaffName() {
        assertThat(entry(null, null, "jane@example.com").recordedBy()).isEqualTo("jane@example.com");
        assertThat(entry(" ", "", "jane@example.com").recordedBy()).isEqualTo("jane@example.com");
    }

    @Test
    void recordedByUsesWhicheverNamePartExists() {
        assertThat(entry("Jane", null, "jane@example.com").recordedBy()).isEqualTo("Jane");
    }

    @Test
    void createdAtIsExposedAsAnInstant() {
        assertThat(entry("Jane", "Doe", "jane@example.com").createdAt()).isEqualTo(CREATED_AT);
    }

    private StockHistoryEntry entry(String firstName, String lastName, String email) {
        return new StockHistoryEntry(1L, 42L, "Flour", "1", "kg", StockTransactionType.RECEIVE,
                new BigDecimal("20"), new BigDecimal("3"), new BigDecimal("23"), "Supplier A", new BigDecimal("2.50"),
                null, null, LocalDate.of(2026, 10, 6), Timestamp.from(CREATED_AT), firstName, lastName, email);
    }
}
