package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.enums.AlertCategory;
import com.bizflow.bizflow.enums.AlertSeverity;

/** Data required to publish an alert, including its optional link to a source record. */
public record AlertDraft(Long businessId, AlertCategory category, AlertSeverity severity,
                         String title, String message, String referenceType, Long referenceId) {
}
