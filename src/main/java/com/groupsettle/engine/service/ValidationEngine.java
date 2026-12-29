package com.groupsettle.engine.service;

import com.groupsettle.engine.exception.InactiveMemberException;
import com.groupsettle.engine.exception.InvalidSplitException;
import com.groupsettle.engine.model.Expense;
import com.groupsettle.engine.model.ExpensePayer;
import com.groupsettle.engine.model.ExpenseShare;
import com.groupsettle.engine.model.Member;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Enforces all domain invariants on trip members and source expenses before balance/settlement calculation.
 */
public class ValidationEngine {

    /**
     * Validates all members (non-duplicate IDs) and returns an indexed lookup map.
     */
    public Map<String, Member> validateAndIndexMembers(List<Member> members) {
        Objects.requireNonNull(members, "members must not be null");
        Map<String, Member> index = new HashMap<>(members.size() * 2);
        for (Member member : members) {
            Objects.requireNonNull(member, "member entry must not be null");
            if (index.put(member.id(), member) != null) {
                throw new InvalidSplitException("Duplicate member id in trip: " + member.id());
            }
        }
        return index;
    }

    /**
     * Validates a single expense against the indexed trip members.
     */
    public void validateExpense(Expense expense, Map<String, Member> membersById) {
        Objects.requireNonNull(expense, "expense must not be null");
        Objects.requireNonNull(membersById, "membersById must not be null");

        if (expense.payers().isEmpty()) {
            throw new InvalidSplitException("Expense must have at least one payer: " + expense.id());
        }
        if (expense.shares().isEmpty()) {
            throw new InvalidSplitException("Expense must have at least one participant share: " + expense.id());
        }

        long payerSum = 0L;
        Set<String> seenPayers = new HashSet<>();
        for (ExpensePayer payer : expense.payers()) {
            requireActiveMember(payer.memberId(), membersById);
            if (!seenPayers.add(payer.memberId())) {
                throw new InvalidSplitException(
                        "Duplicate payer " + payer.memberId() + " in expense " + expense.id());
            }
            payerSum = Math.addExact(payerSum, payer.amountPaise());
        }
        if (payerSum != expense.totalAmountPaise()) {
            throw new InvalidSplitException(
                    "Payer sum (" + payerSum + ") != expense total (" + expense.totalAmountPaise() + ") in " + expense.id());
        }

        long shareSum = 0L;
        Set<String> seenParticipants = new HashSet<>();
        for (ExpenseShare share : expense.shares()) {
            requireActiveMember(share.memberId(), membersById);
            if (!seenParticipants.add(share.memberId())) {
                throw new InvalidSplitException(
                        "Duplicate participant " + share.memberId() + " in expense " + expense.id());
            }
            shareSum = Math.addExact(shareSum, share.amountPaise());
        }
        if (shareSum != expense.totalAmountPaise()) {
            throw new InvalidSplitException(
                    "Share sum (" + shareSum + ") != expense total (" + expense.totalAmountPaise() + ") in " + expense.id());
        }
    }

    private void requireActiveMember(String memberId, Map<String, Member> membersById) {
        Member member = membersById.get(memberId);
        if (member == null) {
            throw new InactiveMemberException("Unknown trip member: " + memberId);
        }
        if (!member.active()) {
            throw new InactiveMemberException("Inactive member cannot participate in expenses: " + memberId);
        }
    }
}
