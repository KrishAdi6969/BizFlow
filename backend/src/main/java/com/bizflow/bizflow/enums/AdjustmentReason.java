package com.bizflow.bizflow.enums;

/** Why a physical count differs from the system quantity. OTHER must be explained in the note. */
public enum AdjustmentReason {
    COUNT_CORRECTION, DAMAGED, EXPIRED, LOST, FOUND, OTHER;

    public boolean requiresNote() {
        return this == OTHER;
    }
}
