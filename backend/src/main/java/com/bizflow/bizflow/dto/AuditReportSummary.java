package com.bizflow.bizflow.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * A saved audit report. {@code source} is {@code "pdf"} or {@code "manual"}.
 * Manual reports have {@code auditDate} and {@code auditor}, and optionally {@code findings} and {@code amount}.
 * PDF reports have a {@code filename}, and those same fields as extracted from the PDF: each is null when the PDF
 * does not contain it.
 */
public record AuditReportSummary(String id, String title, String source, String filename, Instant createdAt,
                                 LocalDate auditDate, String auditor, String findings, BigDecimal amount) {
    public static AuditReportSummary manual(String id, Instant createdAt, CreateManualAuditReportRequest request,
                                            BigDecimal amount) {
        return new AuditReportSummary(id, request.title(), "manual", null, createdAt,
                request.auditDate(), request.auditor(), request.findings(), amount);
    }
}
