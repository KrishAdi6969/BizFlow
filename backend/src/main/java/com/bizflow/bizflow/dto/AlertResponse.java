package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.entity.Alert;
import com.bizflow.bizflow.enums.AlertCategory;
import com.bizflow.bizflow.enums.AlertSeverity;
import com.bizflow.bizflow.repository.AlertWithReadState;

import java.time.Instant;

/** Alert details sent to the client, including whether this user has read it. */
public record AlertResponse(
        Long id,
        AlertCategory category,
        AlertSeverity severity,
        String title,
        String message,
        String referenceType,
        Long referenceId,
        Instant createdAt,
        boolean read
) {
    /** Converts a query row (alert + read flag) into an API response. */
    public static AlertResponse from(AlertWithReadState row) {
        return from(row.alert(), row.read());
    }

    /** Builds an API response from an Alert entity and a read flag. */
    public static AlertResponse from(Alert alert, boolean read) {
        return new AlertResponse(
                alert.getId(),
                alert.getCategory(),
                alert.getSeverity(),
                alert.getTitle(),
                alert.getMessage(),
                alert.getReferenceType(),
                alert.getReferenceId(),
                alert.getCreatedAt() == null ? null : alert.getCreatedAt().toInstant(),
                read
        );
    }
}
