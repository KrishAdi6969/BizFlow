package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.enums.AnomalyReviewOutcome;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * @param outcome whether the purchase turned out to be genuine or a mistake
 * @param note    optional explanation of what the manager found
 */
public record ReviewAnomalyRequest(
        @NotNull(message = "Choose whether the purchase was valid or an error.") AnomalyReviewOutcome outcome,
        @Size(max = 500, message = "Note must be 500 characters or fewer.") String note
) {
}
