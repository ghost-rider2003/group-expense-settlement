package com.groupsettle.engine.split;

import com.groupsettle.engine.model.ExpenseShare;
import java.util.List;

/**
 * Strategy interface for calculating deterministic integer-paise shares for an expense.
 * Demonstrates MCABR1 OOP Interfaces & Polymorphism.
 */
public interface SplitStrategy {

    /**
     * Computes expense shares whose sum must equal {@code totalAmountPaise}.
     */
    List<ExpenseShare> calculateShares(long totalAmountPaise, List<String> participantIds, List<Long> splitInputs);
}
