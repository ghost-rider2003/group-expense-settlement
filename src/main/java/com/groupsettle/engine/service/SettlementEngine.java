package com.groupsettle.engine.service;

import com.groupsettle.engine.ds.DebtGraph;
import com.groupsettle.engine.ds.MaxHeap;
import com.groupsettle.engine.model.MemberBalance;
import com.groupsettle.engine.model.SettlementTransfer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Generates a deterministic, minimal-style greedy settlement plan using Creditor and Debtor MaxHeaps,
 * then builds and verifies the resulting DebtGraph (zero cycles, zero residual balances).
 */
public class SettlementEngine {

    private record BalanceNode(String memberId, long amountPaise) {
    }

    /**
     * Higher amountPaise has higher priority; ties are broken deterministically by smaller memberId.
     */
    private static final Comparator<BalanceNode> NODE_COMPARATOR = (a, b) -> {
        int amountCmp = Long.compare(a.amountPaise(), b.amountPaise());
        if (amountCmp != 0) {
            return amountCmp;
        }
        return b.memberId().compareTo(a.memberId());
    };

    public record SettlementOutcome(List<SettlementTransfer> transfers, DebtGraph debtGraph) {
    }

    public SettlementOutcome generateSettlement(List<MemberBalance> balances) {
        List<String> orderedMemberIds = balances.stream()
                .map(MemberBalance::memberId)
                .sorted()
                .toList();

        DebtGraph debtGraph = new DebtGraph(orderedMemberIds);
        MaxHeap<BalanceNode> creditors = new MaxHeap<>(NODE_COMPARATOR);
        MaxHeap<BalanceNode> debtors = new MaxHeap<>(NODE_COMPARATOR);

        for (MemberBalance balance : balances) {
            long net = balance.netBalancePaise();
            if (net > 0L) {
                creditors.insert(new BalanceNode(balance.memberId(), net));
            } else if (net < 0L) {
                debtors.insert(new BalanceNode(balance.memberId(), Math.negateExact(net)));
            }
        }

        List<SettlementTransfer> transfers = new ArrayList<>();
        while (!creditors.isEmpty() && !debtors.isEmpty()) {
            BalanceNode creditor = creditors.extractMax();
            BalanceNode debtor = debtors.extractMax();

            long transferAmount = Math.min(creditor.amountPaise(), debtor.amountPaise());
            transfers.add(new SettlementTransfer(debtor.memberId(), creditor.memberId(), transferAmount));
            debtGraph.addTransfer(debtor.memberId(), creditor.memberId(), transferAmount);

            long remainingCredit = creditor.amountPaise() - transferAmount;
            long remainingDebt = debtor.amountPaise() - transferAmount;

            if (remainingCredit > 0L) {
                creditors.insert(new BalanceNode(creditor.memberId(), remainingCredit));
            }
            if (remainingDebt > 0L) {
                debtors.insert(new BalanceNode(debtor.memberId(), remainingDebt));
            }
        }

        if (!creditors.isEmpty() || !debtors.isEmpty()) {
            throw new IllegalStateException("Settlement did not exhaust all creditors and debtors");
        }

        verifySettlementInvariants(balances, debtGraph);
        return new SettlementOutcome(List.copyOf(transfers), debtGraph);
    }

    private void verifySettlementInvariants(List<MemberBalance> balances, DebtGraph debtGraph) {
        if (debtGraph.hasCycle()) {
            throw new IllegalStateException("Settlement DebtGraph contains a cycle");
        }
        for (MemberBalance balance : balances) {
            long residual = Math.subtractExact(balance.netBalancePaise(), debtGraph.netFlowPaise(balance.memberId()));
            if (residual != 0L) {
                throw new IllegalStateException(
                        "Settlement simulation failed for member " + balance.memberId() + ": residual=" + residual);
            }
        }
    }
}
