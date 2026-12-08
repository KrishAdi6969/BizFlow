package com.bizflow.bizflow.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.sql.Timestamp;

/** Records that a specific user has read/dismissed a specific {@link Alert}. */
@Entity
@Table(name = "alert_reads")
@Getter
@Setter
@NoArgsConstructor
public class AlertRead {

    @EmbeddedId
    private AlertReadId id;

    @CreationTimestamp
    @Column(name = "read_at", nullable = false, updatable = false)
    private Timestamp readAt;

    public static AlertRead of(Long alertId, Long userId) {
        AlertRead receipt = new AlertRead();
        receipt.setId(new AlertReadId(alertId, userId));
        return receipt;
    }
}
