package com.bizflow.bizflow.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;

/** Composite primary key (alert_id, user_id) for per-user alert read receipts. */
@Embeddable
public record AlertReadId(
        @Column(name = "alert_id", nullable = false) Long alertId,
        @Column(name = "user_id", nullable = false) Long userId
) implements Serializable {
}
