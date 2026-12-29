package com.groupsettle.engine.split;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.groupsettle.engine.exception.InvalidAmountException;
import com.groupsettle.engine.exception.InvalidSplitException;
import com.groupsettle.engine.model.ExpenseShare;
import java.util.List;
import org.junit.jupiter.api.Test;

class SplitStrategyTest {

    private final SplitStrategy equalSplit = new EqualSplitStrategy();
    private final SplitStrategy exactSplit = new ExactSplitStrategy();
    private final SplitStrategy percentageSplit = new PercentageSplitStrategy();

    @Test
    void equalSplitDistributesEvenly() {
        List<ExpenseShare> shares = equalSplit.calculateShares(30000L, List.of("A", "B", "C"), List.of());
        assertEquals(List.of(
                new ExpenseShare("A", 10000L),
                new ExpenseShare("B", 10000L),
                new ExpenseShare("C", 10000L)), shares);
    }

    @Test
    void equalSplitConservesOneRupeeAcrossThreePeopleDeterministically() {
        List<ExpenseShare> shares = equalSplit.calculateShares(100L, List.of("C", "A", "B"), List.of());
        assertEquals(List.of(
                new ExpenseShare("A", 34L),
                new ExpenseShare("B", 33L),
                new ExpenseShare("C", 33L)), shares);
        long sum = shares.stream().mapToLong(ExpenseShare::amountPaise).sum();
        assertEquals(100L, sum);
    }

    @Test
    void exactSplitValidatesTotalConservation() {
        List<ExpenseShare> shares = exactSplit.calculateShares(
                10000L,
                List.of("A", "B"),
                List.of(6500L, 3500L));
        assertEquals(2, shares.size());
        assertEquals(6500L, shares.get(0).amountPaise());
        assertEquals(3500L, shares.get(1).amountPaise());
    }

    @Test
    void exactSplitRejectsMismatchedSum() {
        assertThrows(InvalidSplitException.class, () ->
                exactSplit.calculateShares(10000L, List.of("A", "B"), List.of(6000L, 3500L)));
    }

    @Test
    void rejectsNonPositiveExpenseAmountAndDuplicateParticipants() {
        assertThrows(InvalidAmountException.class, () ->
                equalSplit.calculateShares(0L, List.of("A", "B"), List.of()));
        assertThrows(InvalidSplitException.class, () ->
                equalSplit.calculateShares(1000L, List.of("A", "A"), List.of()));
    }

    @Test
    void percentageSplitUsesLargestRemainderDeterministicRounding() {
        // 100 paise split 33.33% / 33.33% / 33.34% -> 33, 33, 34
        List<ExpenseShare> shares = percentageSplit.calculateShares(
                100L,
                List.of("A", "B", "C"),
                List.of(3333L, 3333L, 3334L));
        assertEquals(List.of(
                new ExpenseShare("A", 33L),
                new ExpenseShare("B", 33L),
                new ExpenseShare("C", 34L)), shares);
        assertEquals(100L, shares.stream().mapToLong(ExpenseShare::amountPaise).sum());
    }

    @Test
    void percentageSplitRejectsSumNotEqualTo10000Bps() {
        assertThrows(InvalidSplitException.class, () ->
                percentageSplit.calculateShares(10000L, List.of("A", "B"), List.of(5000L, 4000L)));
    }
}
