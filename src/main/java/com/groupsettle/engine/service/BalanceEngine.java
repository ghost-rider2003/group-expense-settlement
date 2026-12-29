package com.groupsettle.engine.service;

import com.groupsettle.engine.model.Expense;
import com.groupsettle.engine.model.ExpensePayer;
import com.groupsettle.engine.model.ExpenseShare;
import com.groupsettle.engine.model.Member;
import com.groupsettle.engine.model.MemberBalance;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Aggregates totalPaid, totalShare, and netBalance (= totalPaid - totalShare) per member using O(1) hashing.
 */
public class BalanceEngine {

    public List<MemberBalance> calculateBalances(List<Member> members, List<Expense> expenses) {
        Map<String, Long> paidByMember = new HashMap<>(members.size() * 2);
        Map<String, Long> shareByMember = new HashMap<>(members.size() * 2);

        for (Member member : members) {
            paidByMember.put(member.id(), 0L);
            shareByMember.put(member.id(), 0L);
        }

        for (Expense expense : expenses) {
            for (ExpensePayer payer : expense.payers()) {
                paidByMember.merge(payer.memberId(), payer.amountPaise(), Math::addExact);
            }
            for (ExpenseShare share : expense.shares()) {
                shareByMember.merge(share.memberId(), share.amountPaise(), Math::addExact);
            }
        }

        List<MemberBalance> balances = new ArrayList<>(members.size());
        List<Member> sortedMembers = members.stream()
                .sorted(Comparator.comparing(Member::id))
                .toList();

        long netSum = 0L;
        for (Member member : sortedMembers) {
            long paid = paidByMember.getOrDefault(member.id(), 0L);
            long share = shareByMember.getOrDefault(member.id(), 0L);
            long net = Math.subtractExact(paid, share);
            netSum = Math.addExact(netSum, net);
            balances.add(new MemberBalance(member.id(), paid, share, net));
        }

        if (netSum != 0L) {
            throw new IllegalStateException("Balance conservation invariant violated: sum=" + netSum);
        }
        return List.copyOf(balances);
    }
}
