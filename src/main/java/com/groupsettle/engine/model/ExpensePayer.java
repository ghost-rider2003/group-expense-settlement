package com.groupsettle.engine.model;

import com.groupsettle.engine.exception.InvalidAmountException;

/**
 * Represents a member's actual payment contribution toward an expense in integer paise.
 */
public record ExpensePayer(String memberId, long amountPaise) {

    public ExpensePayer {
        if (memberId == null || memberId.isBlank()) {
            throw new IllegalArgumentException("Payer memberId must not be blank");
        }
        if (amountPaise <= 0) {
            throw new InvalidAmountException("Payer amount must be positive: " + amountPaise);
        }
    }
}
