package com.fintech.common.event;

/**
 * Failure classification for DLQ routing
 */
public enum FailureClassification {
    TRANSIENT,
    PERMANENT
}
