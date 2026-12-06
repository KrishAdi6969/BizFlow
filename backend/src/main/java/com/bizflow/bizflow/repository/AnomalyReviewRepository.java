package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.dto.AnomalyReview;
import com.bizflow.bizflow.enums.AnomalyReviewOutcome;
import com.bizflow.bizflow.enums.AnomalyType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reviewed procurement anomalies: the audit history of what managers concluded about each flagged purchase.
 * Types are stored comma-separated and reasons newline-separated (reasons never contain a newline).
 */
@Repository
public class AnomalyReviewRepository {
    private static final String REASON_SEPARATOR = "\n";

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;

    public AnomalyReviewRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.namedJdbc = new NamedParameterJdbcTemplate(jdbc);
    }

    private static final RowMapper<AnomalyReview> ROW = (rs, row) -> new AnomalyReview(
            rs.getLong("id"), rs.getLong("transaction_id"), rs.getString("item_name"), rs.getString("unit"),
            rs.getString("supplier"), rs.getString("purchaser"), rs.getObject("purchase_date", LocalDate.class),
            rs.getBigDecimal("quantity"), rs.getBigDecimal("unit_cost"), rs.getBigDecimal("amount"),
            Arrays.stream(rs.getString("anomaly_types").split(",")).map(AnomalyType::valueOf).toList(),
            List.of(rs.getString("reasons").split(REASON_SEPARATOR)),
            AnomalyReviewOutcome.valueOf(rs.getString("outcome")), rs.getString("note"),
            reviewer(rs.getString("first_name"), rs.getString("last_name"), rs.getString("email")),
            rs.getObject("reviewed_at", LocalDateTime.class).toInstant(ZoneOffset.UTC));

    private static final String SELECT = """
            SELECT r.id, r.transaction_id, r.item_name, r.unit, r.supplier, r.purchaser, r.purchase_date,
                   r.quantity, r.unit_cost, r.amount, r.anomaly_types, r.reasons, r.outcome, r.note, r.reviewed_at,
                   s.first_name, s.last_name, u.email
            FROM anomaly_review r
            JOIN users u ON u.id = r.reviewed_by
            LEFT JOIN staffs s ON s.user_id = r.reviewed_by AND s.business_id = r.business_id
            """;

    /** Every review of the business, most recently reviewed first. */
    public List<AnomalyReview> findByBusinessId(long businessId) {
        return jdbc.query(SELECT + " WHERE r.business_id = ? ORDER BY r.reviewed_at DESC, r.id DESC", ROW,
                businessId);
    }

    public AnomalyReview findById(long id) {
        return jdbc.queryForObject(SELECT + " WHERE r.id = ?", ROW, id);
    }

    public boolean existsByTransactionId(long businessId, long transactionId) {
        String sql = "SELECT COUNT(*) FROM anomaly_review WHERE business_id = ? AND transaction_id = ?";
        Integer count = jdbc.queryForObject(sql, Integer.class, businessId, transactionId);
        return count != null && count > 0;
    }

    /** Ids of the reviewed purchases dated between {@code start} and {@code end}, inclusive. */
    public Set<Long> findReviewedTransactionIds(long businessId, LocalDate start, LocalDate end) {
        return new HashSet<>(jdbc.queryForList("""
                SELECT transaction_id FROM anomaly_review
                WHERE business_id = ? AND purchase_date BETWEEN ? AND ?
                """, Long.class, businessId, start, end));
    }

    /** @return the id of the new review */
    public long insert(long businessId, long reviewedBy, AnomalyReview review) {
        String sql = """
                INSERT INTO anomaly_review (business_id, transaction_id, item_name, unit, supplier, purchaser,
                                            purchase_date, quantity, unit_cost, amount, anomaly_types, reasons,
                                            outcome, note, reviewed_by, reviewed_at)
                VALUES (:businessId, :transactionId, :itemName, :unit, :supplier, :purchaser,
                        :purchaseDate, :quantity, :unitCost, :amount, :types, :reasons,
                        :outcome, :note, :reviewedBy, :reviewedAt)
                """;
        String types = review.types().stream().map(Enum::name).collect(Collectors.joining(","));
        String reasons = String.join(REASON_SEPARATOR, review.reasons());
        LocalDateTime reviewedAt = LocalDateTime.ofInstant(review.reviewedAt(), ZoneOffset.UTC);
        var parameters = new MapSqlParameterSource();
        parameters.addValue("businessId", businessId, Types.BIGINT);
        parameters.addValue("transactionId", review.transactionId(), Types.BIGINT);
        parameters.addValue("itemName", review.itemName(), Types.VARCHAR);
        parameters.addValue("unit", review.unit(), Types.VARCHAR);
        parameters.addValue("supplier", review.supplier(), Types.VARCHAR);
        parameters.addValue("purchaser", review.purchaser(), Types.VARCHAR);
        parameters.addValue("purchaseDate", review.purchaseDate());
        parameters.addValue("quantity", review.quantity(), Types.DECIMAL);
        parameters.addValue("unitCost", review.unitCost(), Types.DECIMAL);
        parameters.addValue("amount", review.amount(), Types.DECIMAL);
        parameters.addValue("types", types, Types.VARCHAR);
        parameters.addValue("reasons", reasons, Types.VARCHAR);
        parameters.addValue("outcome", review.outcome().name(), Types.VARCHAR);
        parameters.addValue("note", review.note(), Types.VARCHAR);
        parameters.addValue("reviewedBy", reviewedBy, Types.BIGINT);
        parameters.addValue("reviewedAt", reviewedAt);

        KeyHolder key = new GeneratedKeyHolder();
        namedJdbc.update(sql, parameters, key);
        return Objects.requireNonNull(key.getKey()).longValue();
    }

    // Staff name when there is one, otherwise the login email
    private static String reviewer(String firstName, String lastName, String email) {
        String name = ((firstName == null ? "" : firstName.trim()) + " "
                + (lastName == null ? "" : lastName.trim())).trim();
        return name.isEmpty() ? email : name;
    }
}
