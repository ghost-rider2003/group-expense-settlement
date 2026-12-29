package com.groupsettle.engine.split;

import com.groupsettle.engine.exception.InvalidAmountException;
import com.groupsettle.engine.exception.InvalidSplitException;
import com.groupsettle.engine.model.ExpenseShare;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Splits an expense using caller-supplied exact integer-paise amounts per participant.
 * Rejects the split unless the sum of exact shares equals totalAmountPaise.
 */
public class ExactSplitStrategy implements SplitStrategy {

    @Override
    public List<ExpenseShare> calculateShares(long totalAmountPaise, List<String> participantIds, List<Long> exactAmountsPaise) {
        if (totalAmountPaise <= 0) {
            throw new InvalidAmountException("Expense total must be positive: " + totalAmountPaise);
        }
        if (participantIds == null || participantIds.isEmpty()) {
            throw new InvalidSplitException("At least one participant is required for exact split");
        }
        if (exactAmountsPaise == null || exactAmountsPaise.size() != participantIds.size()) {
            throw new InvalidSplitException("Exact amounts count must match participants count");
        }

        Set<String> seen = new HashSet<>();
        List<ExpenseShare> shares = new ArrayList<>(participantIds.size());
        long sum = 0L;

        for (int i = 0; i < participantIds.size(); i++) {
            String id = participantIds.get(i);
            Long amount = exactAmountsPaise.get(i);
            if (id == null || id.isBlank()) {
                throw new InvalidSplitException("Participant id must not be blank");
            }
            if (!seen.add(id)) {
                throw new InvalidSplitException("Duplicate participant in exact split: " + id);
            }
            if (amount == null || amount < 0) {
                throw new InvalidAmountException("Exact share amount must be non-negative for member: " + id);
            }
            sum = Math.addExact(sum, amount);
            shares.add(new ExpenseShare(id, amount));
        }

        if (sum != totalAmountPaise) {
            throw new InvalidSplitException(
                    "Exact shares sum (" + sum + ") does not equal expense total (" + totalAmountPaise + ")");
        }
        return List.copyOf(shares);
    }
}
