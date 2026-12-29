package com.groupsettle.engine.model;

import com.groupsettle.engine.exception.InvalidAmountException;

/**
 * Represents a member's fair share of an expense in integer paise.
 */
public record ExpenseShare(String memberId, long amountPaise) {

    public ExpenseShare {
        if (memberId == null || memberId.isBlank()) {
            throw new IllegalArgumentException("Share memberId must not be blank");
        }
        if (amountPaise < 0) {
            throw new InvalidAmountException("Share amount cannot be negative: " + amountPaise);
        }
    }
}
