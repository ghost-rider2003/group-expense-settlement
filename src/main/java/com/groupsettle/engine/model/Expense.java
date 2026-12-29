package com.groupsettle.engine.model;

import com.groupsettle.engine.exception.InvalidAmountException;
import java.util.List;
import java.util.Objects;

/**
 * Immutable source expense record. All monetary values are in integer paise.
 */
public record Expense(
        String id,
        String description,
        long totalAmountPaise,
        SplitType splitType,
        List<ExpensePayer> payers,
        List<ExpenseShare> shares) {

    public Expense {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Expense id must not be blank");
        }
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Expense description must not be blank");
        }
        if (totalAmountPaise <= 0) {
            throw new InvalidAmountException("Expense totalAmountPaise must be positive: " + totalAmountPaise);
        }
        Objects.requireNonNull(splitType, "splitType must not be null");
        payers = List.copyOf(Objects.requireNonNull(payers, "payers must not be null"));
        shares = List.copyOf(Objects.requireNonNull(shares, "shares must not be null"));
    }
}
