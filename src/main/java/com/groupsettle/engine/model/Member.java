package com.groupsettle.engine.model;

/**
 * Immutable representation of a trip participant.
 */
public record Member(String id, String displayName, boolean active) {

    public Member {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Member id must not be blank");
        }
        if (displayName == null || displayName.isBlank()) {
            throw new IllegalArgumentException("Member displayName must not be blank");
        }
    }

    public static Member active(String id, String displayName) {
        return new Member(id, displayName, true);
    }

    public static Member inactive(String id, String displayName) {
        return new Member(id, displayName, false);
    }
}
