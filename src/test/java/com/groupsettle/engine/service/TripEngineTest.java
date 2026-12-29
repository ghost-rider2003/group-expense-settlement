package com.groupsettle.engine.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.groupsettle.engine.exception.InactiveMemberException;
import com.groupsettle.engine.exception.InvalidSplitException;
import com.groupsettle.engine.model.Expense;
import com.groupsettle.engine.model.ExpensePayer;
import com.groupsettle.engine.model.ExpenseShare;
import com.groupsettle.engine.model.Member;
import com.groupsettle.engine.model.MemberBalance;
import com.groupsettle.engine.model.SettlementTransfer;
import com.groupsettle.engine.model.SplitType;
import com.groupsettle.engine.model.TripCalculationResult;
import com.groupsettle.engine.split.EqualSplitStrategy;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class TripEngineTest {

    private final TripEngine engine = new TripEngine();
    private final EqualSplitStrategy equalSplit = new EqualSplitStrategy();

    @Test
    void singleExpense300PaidByAForABCEqually() {
        List<Member> members = List.of(
                Member.active("A", "Alice"),
                Member.active("B", "Bob"),
                Member.active("C", "Charlie"));

        Expense dinner = new Expense(
                "exp-1",
                "Dinner",
                30000L,
                SplitType.EQUAL,
                List.of(new ExpensePayer("A", 30000L)),
                equalSplit.calculateShares(30000L, List.of("A", "B", "C"), List.of()));

        TripCalculationResult result = engine.calculateTrip(members, List.of(dinner));
        Map<String, Long> netById = result.balances().stream()
                .collect(Collectors.toMap(MemberBalance::memberId, MemberBalance::netBalancePaise));

        assertEquals(20000L, netById.get("A"));
        assertEquals(-10000L, netById.get("B"));
        assertEquals(-10000L, netById.get("C"));
        assertEquals(List.of(
                new SettlementTransfer("B", "A", 10000L),
                new SettlementTransfer("C", "A", 10000L)), result.transfers());
        assertFalse(result.debtGraph().hasCycle());
    }

    @Test
    void blueprintRealTripBenchmarkFiveMembers17400Inr() {
        List<Member> members = List.of(
                Member.active("harshal", "Harshal"),
                Member.active("amit", "Amit"),
                Member.active("rahul", "Rahul"),
                Member.active("sameer", "Sameer"),
                Member.active("pratik", "Pratik"));

        List<String> allIds = List.of("harshal", "amit", "rahul", "sameer", "pratik");
        long total = 1_740_000L; // ₹17,400.00 in paise

        Expense tripBulk = new Expense(
                "exp-1",
                "Group Trip Expenses",
                total,
                SplitType.EQUAL,
                List.of(
                        new ExpensePayer("harshal", 1_200_000L),
                        new ExpensePayer("amit", 240_000L),
                        new ExpensePayer("rahul", 300_000L)),
                equalSplit.calculateShares(total, allIds, List.of()));

        TripCalculationResult result = engine.calculateTrip(members, List.of(tripBulk));
        Map<String, Long> netById = result.balances().stream()
                .collect(Collectors.toMap(MemberBalance::memberId, MemberBalance::netBalancePaise));

        assertEquals(852_000L, netById.get("harshal"));
        assertEquals(-108_000L, netById.get("amit"));
        assertEquals(-48_000L, netById.get("rahul"));
        assertEquals(-348_000L, netById.get("sameer"));
        assertEquals(-348_000L, netById.get("pratik"));
        assertEquals(0L, result.balances().stream().mapToLong(MemberBalance::netBalancePaise).sum());
        assertEquals(4, result.transfers().size());
        assertTrue(result.transfers().stream().allMatch(t -> t.toMemberId().equals("harshal")));
    }

    @Test
    void subsetParticipationExcludesNonParticipants() {
        List<Member> members = List.of(
                Member.active("A", "Alice"),
                Member.active("B", "Bob"),
                Member.active("C", "Charlie"));

        Expense cab = new Expense(
                "exp-cab",
                "Airport Cab",
                20000L,
                SplitType.EQUAL,
                List.of(new ExpensePayer("A", 20000L)),
                equalSplit.calculateShares(20000L, List.of("A", "B"), List.of()));

        TripCalculationResult result = engine.calculateTrip(members, List.of(cab));
        Map<String, Long> netById = result.balances().stream()
                .collect(Collectors.toMap(MemberBalance::memberId, MemberBalance::netBalancePaise));

        assertEquals(10000L, netById.get("A"));
        assertEquals(-10000L, netById.get("B"));
        assertEquals(0L, netById.get("C"));
        assertEquals(List.of(new SettlementTransfer("B", "A", 10000L)), result.transfers());
    }

    @Test
    void everyonePaidExactShareProducesZeroSettlements() {
        List<Member> members = List.of(Member.active("A", "Alice"), Member.active("B", "Bob"));
        Expense settled = new Expense(
                "exp-1",
                "Coffee",
                10000L,
                SplitType.EXACT,
                List.of(new ExpensePayer("A", 5000L), new ExpensePayer("B", 5000L)),
                List.of(new ExpenseShare("A", 5000L), new ExpenseShare("B", 5000L)));

        TripCalculationResult result = engine.calculateTrip(members, List.of(settled));
        assertTrue(result.transfers().isEmpty());
        assertTrue(result.balances().stream().allMatch(b -> b.netBalancePaise() == 0L));
    }

    @Test
    void rejectsInactiveMemberAndMismatchedPayers() {
        List<Member> members = List.of(
                Member.active("A", "Alice"),
                Member.inactive("B", "Bob"));

        Expense withInactive = new Expense(
                "exp-1",
                "Snack",
                1000L,
                SplitType.EQUAL,
                List.of(new ExpensePayer("A", 1000L)),
                List.of(new ExpenseShare("A", 500L), new ExpenseShare("B", 500L)));

        assertThrows(InactiveMemberException.class, () -> engine.calculateTrip(members, List.of(withInactive)));

        List<Member> activeMembers = List.of(Member.active("A", "Alice"), Member.active("B", "Bob"));
        Expense badPayerSum = new Expense(
                "exp-2",
                "Snack",
                1000L,
                SplitType.EQUAL,
                List.of(new ExpensePayer("A", 900L)),
                List.of(new ExpenseShare("A", 500L), new ExpenseShare("B", 500L)));

        assertThrows(InvalidSplitException.class, () -> engine.calculateTrip(activeMembers, List.of(badPayerSum)));
    }
}
