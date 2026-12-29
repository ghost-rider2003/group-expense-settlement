package com.groupsettle.engine.split;

import com.groupsettle.engine.exception.InvalidAmountException;
import com.groupsettle.engine.exception.InvalidSplitException;
import com.groupsettle.engine.model.ExpenseShare;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Splits an expense equally across unique participants.
 * Remainder paise (total % count) are distributed +1 paisa each in deterministic memberId order.
 */
public class EqualSplitStrategy implements SplitStrategy {

    @Override
    public List<ExpenseShare> calculateShares(long totalAmountPaise, List<String> participantIds, List<Long> splitInputs) {
        if (totalAmountPaise <= 0) {
            throw new InvalidAmountException("Expense total must be positive: " + totalAmountPaise);
        }
        if (participantIds == null || participantIds.isEmpty()) {
            throw new InvalidSplitException("At least one participant is required for equal split");
        }

        Set<String> seen = new HashSet<>();
        List<String> sortedIds = new ArrayList<>(participantIds.size());
        for (String id : participantIds) {
            if (id == null || id.isBlank()) {
                throw new InvalidSplitException("Participant id must not be blank");
            }
            if (!seen.add(id)) {
                throw new InvalidSplitException("Duplicate participant in equal split: " + id);
            }
            sortedIds.add(id);
        }
        sortedIds.sort(String::compareTo);

        int count = sortedIds.size();
        long baseShare = totalAmountPaise / count;
        long remainder = totalAmountPaise % count;

        List<ExpenseShare> shares = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            long share = baseShare + (i < remainder ? 1L : 0L);
            shares.add(new ExpenseShare(sortedIds.get(i), share));
        }
        return List.copyOf(shares);
    }
}
