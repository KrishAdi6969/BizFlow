package com.bizflow.bizflow.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Audit report details typed in by the user. Title, audit date and auditor are required;
 * findings and amount are optional.
 *
 * @param auditDate ISO date ({@code yyyy-MM-dd}); cannot be in the future
 */
public record CreateManualAuditReportRequest(
        @NotBlank(message = "Report title is required.")
        @Size(max = 100, message = "Report title must be at most 100 characters.") String title,
        @NotNull(message = "Audit date is required.")
        @PastOrPresent(message = "Audit date cannot be in the future.") LocalDate auditDate,
        @NotBlank(message = "Auditor is required.")
        @Size(max = 100, message = "Auditor must be at most 100 characters.") String auditor,
        @Size(max = 2000, message = "Findings must be at most 2000 characters.") String findings,
        @DecimalMin(value = "0", message = "Amount cannot be negative.")
        @Digits(integer = 13, fraction = 2, message = "Amount must have at most 13 integer digits and two decimal places.")
        BigDecimal amount) {

    public CreateManualAuditReportRequest {
        title = title == null ? null : title.strip();
        auditor = auditor == null ? null : auditor.strip();
        findings = findings == null || findings.isBlank() ? null : findings.strip();
    }
}
