package com.groupsettle.engine.model;

import com.groupsettle.engine.exception.InvalidAmountException;

/**
 * Derived settlement instruction: "fromMemberId -> toMemberId amountPaise".
 */
public record SettlementTransfer(
        String fromMemberId,
        String toMemberId,
        long amountPaise) {

    public SettlementTransfer {
        if (fromMemberId == null || fromMemberId.isBlank()) {
            throw new IllegalArgumentException("fromMemberId must not be blank");
        }
        if (toMemberId == null || toMemberId.isBlank()) {
            throw new IllegalArgumentException("toMemberId must not be blank");
        }
        if (fromMemberId.equals(toMemberId)) {
            throw new IllegalArgumentException("Self-transfer is not allowed: " + fromMemberId);
        }
        if (amountPaise <= 0) {
            throw new InvalidAmountException("Transfer amount must be positive: " + amountPaise);
        }
    }
}
