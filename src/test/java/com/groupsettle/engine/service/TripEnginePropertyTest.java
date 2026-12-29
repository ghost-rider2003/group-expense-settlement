package com.groupsettle.engine.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.groupsettle.engine.model.Expense;
import com.groupsettle.engine.model.ExpensePayer;
import com.groupsettle.engine.model.ExpenseShare;
import com.groupsettle.engine.model.Member;
import com.groupsettle.engine.model.MemberBalance;
import com.groupsettle.engine.model.SettlementTransfer;
import com.groupsettle.engine.model.SplitType;
import com.groupsettle.engine.model.TripCalculationResult;
import com.groupsettle.engine.split.EqualSplitStrategy;
import com.groupsettle.engine.split.PercentageSplitStrategy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Property-based tests verifying all 7 mathematical invariants across 200 randomized valid trips.
 */
class TripEnginePropertyTest {

    private final TripEngine engine = new TripEngine();
    private final EqualSplitStrategy equalSplit = new EqualSplitStrategy();
    private final PercentageSplitStrategy percentageSplit = new PercentageSplitStrategy();

    @Test
    void allSevenMathematicalInvariantsHoldAcross200RandomTrips() {
        Random random = new Random(20261229L);

        for (int trial = 0; trial < 200; trial++) {
            int memberCount = 2 + random.nextInt(14);
            List<Member> members = new ArrayList<>(memberCount);
            List<String> memberIds = new ArrayList<>(memberCount);
            for (int m = 0; m < memberCount; m++) {
                String id = String.format("m%02d", m);
                members.add(Member.active(id, "Member " + m));
                memberIds.add(id);
            }

            int expenseCount = 1 + random.nextInt(40);
            List<Expense> expenses = new ArrayList<>(expenseCount);
            for (int e = 0; e < expenseCount; e++) {
                long totalPaise = 1L + random.nextInt(500_000);
                List<ExpensePayer> payers = randomPayers(random, memberIds, totalPaise);
                List<String> participants = randomSubset(random, memberIds);
                boolean usePercentage = random.nextBoolean();
                SplitType splitType = usePercentage ? SplitType.PERCENTAGE : SplitType.EQUAL;
                List<ExpenseShare> shares = usePercentage
                        ? percentageSplit.calculateShares(totalPaise, participants, randomBasisPoints(random, participants.size()))
                        : equalSplit.calculateShares(totalPaise, participants, List.of());

                // Invariant 1 & 2: sum(payers) == total && sum(shares) == total
                assertEquals(totalPaise, payers.stream().mapToLong(ExpensePayer::amountPaise).sum());
                assertEquals(totalPaise, shares.stream().mapToLong(ExpenseShare::amountPaise).sum());

                expenses.add(new Expense("exp-" + e, "Item " + e, totalPaise, splitType, payers, shares));
            }

            TripCalculationResult result = engine.calculateTrip(members, expenses);

            // Determinism check: running again produces identical output
            TripCalculationResult repeat = engine.calculateTrip(members, expenses);
            assertEquals(result.balances(), repeat.balances());
            assertEquals(result.transfers(), repeat.transfers());

            // Invariant 4: sum(all member balances) == 0
            long balanceSum = result.balances().stream().mapToLong(MemberBalance::netBalancePaise).sum();
            assertEquals(0L, balanceSum);

            // Invariant 5 & 6: No self-transfers, strictly positive amounts, acyclic DebtGraph
            assertFalse(result.debtGraph().hasCycle());
            Map<String, Long> simulatedNet = new HashMap<>();
            for (MemberBalance b : result.balances()) {
                simulatedNet.put(b.memberId(), b.netBalancePaise());
            }
            for (SettlementTransfer t : result.transfers()) {
                assertNotEquals(t.fromMemberId(), t.toMemberId());
                assertTrue(t.amountPaise() > 0L);
                simulatedNet.merge(t.fromMemberId(), t.amountPaise(), Math::addExact);
                simulatedNet.merge(t.toMemberId(), -t.amountPaise(), Math::addExact);
            }

            // Invariant 7: Applying all transfers leaves every member at 0
            for (Long remaining : simulatedNet.values()) {
                assertEquals(0L, remaining);
            }
        }
    }

    private List<ExpensePayer> randomPayers(Random random, List<String> memberIds, long totalPaise) {
        int maxPayers = Math.min(3, memberIds.size());
        int payerCount = 1 + random.nextInt(maxPayers);
        List<String> shuffled = new ArrayList<>(memberIds);
        Collections.shuffle(shuffled, random);

        List<ExpensePayer> payers = new ArrayList<>(payerCount);
        long remaining = totalPaise;
        for (int i = 0; i < payerCount - 1 && remaining > 1; i++) {
            long part = 1L + (Math.abs(random.nextLong()) % (remaining - 1));
            payers.add(new ExpensePayer(shuffled.get(i), part));
            remaining -= part;
        }
        payers.add(new ExpensePayer(shuffled.get(payers.size()), remaining));
        return payers;
    }

    private List<String> randomSubset(Random random, List<String> memberIds) {
        List<String> shuffled = new ArrayList<>(memberIds);
        Collections.shuffle(shuffled, random);
        int count = 1 + random.nextInt(memberIds.size());
        return shuffled.subList(0, count);
    }

    private List<Long> randomBasisPoints(Random random, int count) {
        List<Long> bps = new ArrayList<>(count);
        long remaining = PercentageSplitStrategy.TOTAL_BASIS_POINTS;
        for (int i = 0; i < count - 1; i++) {
            long part = remaining > 0 ? Math.abs(random.nextLong()) % (remaining + 1) : 0L;
            bps.add(part);
            remaining -= part;
        }
        bps.add(remaining);
        return bps;
    }
}
