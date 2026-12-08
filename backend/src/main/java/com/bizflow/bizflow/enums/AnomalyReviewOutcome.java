package com.bizflow.bizflow.enums;

/** A manager's conclusion after investigating an anomaly. */
public enum AnomalyReviewOutcome {
    /** The purchase was genuine. */
    VALID,
    /** The purchase was a mistake (wrong entry, overcharge, duplicate, ...). */
    ERROR
}
