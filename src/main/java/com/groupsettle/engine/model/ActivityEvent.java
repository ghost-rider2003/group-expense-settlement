package com.groupsettle.engine.model;

import java.time.Instant;
import java.util.Objects;

/**
 * Immutable audit trail event for trip mutations (MCAL11 Queue & Blueprint Section 11).
 */
public record ActivityEvent(
        String id,
        String actor,
        EventType eventType,
        String entityId,
        String summary,
        Instant timestamp) {

    public enum EventType {
        MEMBER_ADDED,
        EXPENSE_ADDED,
        EXPENSE_EDITED,
        EXPENSE_DELETED,
        EXPENSE_UNDONE,
        SETTLEMENT_MARKED_PAID
    }

    public ActivityEvent {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("ActivityEvent id must not be blank");
        }
        if (actor == null || actor.isBlank()) {
            throw new IllegalArgumentException("ActivityEvent actor must not be blank");
        }
        Objects.requireNonNull(eventType, "eventType must not be null");
        Objects.requireNonNull(entityId, "entityId must not be null");
        Objects.requireNonNull(summary, "summary must not be null");
        Objects.requireNonNull(timestamp, "timestamp must not be null");
    }
}
