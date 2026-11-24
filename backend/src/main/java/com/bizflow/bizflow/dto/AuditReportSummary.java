package com.bizflow.bizflow.dto;

import java.time.Instant;

public record AuditReportSummary(String id, String title, String source, String filename, Instant createdAt) {
}
