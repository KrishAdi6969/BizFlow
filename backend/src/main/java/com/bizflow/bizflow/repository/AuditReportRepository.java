package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.dto.AuditReportSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class AuditReportRepository {
    private final JdbcTemplate jdbc;

    public List<AuditReportSummary> findByBusinessId(long businessId) {
        return jdbc.query("""
                SELECT id, title, source, filename, created_at, audit_date, auditor, findings, amount
                FROM audit_report
                WHERE business_id = ?
                ORDER BY created_at DESC, id DESC
                """, (rs, row) -> new AuditReportSummary(rs.getString("id"), rs.getString("title"),
                rs.getString("source"), rs.getString("filename"),
                rs.getObject("created_at", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                rs.getObject("audit_date", LocalDate.class), rs.getString("auditor"),
                rs.getString("findings"), rs.getBigDecimal("amount")), businessId);
    }

    public void insert(AuditReportSummary report, long businessId, long userId, byte[] contents) {
        insert(report, businessId, userId);
        jdbc.update("INSERT INTO audit_report_file (report_id, contents) VALUES (?, ?)", report.id(), contents);
    }

    public void insert(AuditReportSummary report, long businessId, long userId) {
        LocalDateTime createdAt = LocalDateTime.ofInstant(report.createdAt(), ZoneOffset.UTC);
        jdbc.update("""
                INSERT INTO audit_report (id, business_id, created_by, source, title, filename, created_at,
                                          audit_date, auditor, findings, amount)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, report.id(), businessId, userId, report.source(), report.title(), report.filename(), createdAt,
                report.auditDate(), report.auditor(), report.findings(), report.amount());
    }

    /** @return whether a report was deleted; its stored PDF is removed by the cascading foreign key */
    public boolean deleteByIdAndBusinessId(String id, long businessId) {
        return jdbc.update("DELETE FROM audit_report WHERE id = ? AND business_id = ?", id, businessId) > 0;
    }
}
