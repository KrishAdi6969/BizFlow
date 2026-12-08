package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.dto.AuditReportSummary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Repository
public class AuditReportRepository {
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;

    public AuditReportRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.namedJdbc = new NamedParameterJdbcTemplate(jdbc);
    }

    private static final RowMapper<AuditReportSummary> REPORT_ROW = (rs, row) -> {
        LocalDateTime createdAt = rs.getObject("created_at", LocalDateTime.class);
        LocalDate date = rs.getObject("audit_date", LocalDate.class);
        return new AuditReportSummary(rs.getString("id"), rs.getString("title"), rs.getString("source"),
                rs.getString("filename"), createdAt.toInstant(ZoneOffset.UTC), date,
                rs.getString("auditor"), rs.getString("findings"), rs.getBigDecimal("amount"));
    };

    public List<AuditReportSummary> findByBusinessId(long businessId) {
        return jdbc.query("""
                SELECT id, title, source, filename, created_at, audit_date, auditor, findings, amount
                FROM audit_report
                WHERE business_id = ?
                ORDER BY created_at DESC, id DESC
                """, REPORT_ROW, businessId);
    }

    public void insert(AuditReportSummary report, long businessId, long userId, byte[] contents) {
        insert(report, businessId, userId);
        jdbc.update("INSERT INTO audit_report_file (report_id, contents) VALUES (?, ?)", report.id(), contents);
    }

    public void insert(AuditReportSummary report, long businessId, long userId) {
        LocalDateTime createdAt = LocalDateTime.ofInstant(report.createdAt(), ZoneOffset.UTC);
        String sql = """
                INSERT INTO audit_report (id, business_id, created_by, source, title, filename, created_at,
                                          audit_date, auditor, findings, amount)
                VALUES (:id, :businessId, :userId, :source, :title, :filename, :createdAt,
                        :auditDate, :auditor, :findings, :amount)
                """;
        var values = new MapSqlParameterSource();
        values.addValue("id", report.id());
        values.addValue("businessId", businessId);
        values.addValue("userId", userId);
        values.addValue("source", report.source());
        values.addValue("title", report.title());
        values.addValue("filename", report.filename());
        values.addValue("createdAt", createdAt);
        values.addValue("auditDate", report.auditDate());
        values.addValue("auditor", report.auditor());
        values.addValue("findings", report.findings());
        values.addValue("amount", report.amount());
        namedJdbc.update(sql, values);
    }

    /** @return whether a report was deleted; its stored PDF is removed by the cascading foreign key */
    public boolean deleteByIdAndBusinessId(String id, long businessId) {
        return jdbc.update("DELETE FROM audit_report WHERE id = ? AND business_id = ?", id, businessId) > 0;
    }
}
