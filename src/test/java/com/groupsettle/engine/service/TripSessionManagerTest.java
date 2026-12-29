package com.groupsettle.engine.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.groupsettle.engine.ds.ExpenseSorterAndSearcher;
import com.groupsettle.engine.model.ActivityEvent;
import com.groupsettle.engine.model.Expense;
import com.groupsettle.engine.model.ExpensePayer;
import com.groupsettle.engine.model.Member;
import com.groupsettle.engine.model.SettlementTransfer;
import com.groupsettle.engine.model.SplitType;
import com.groupsettle.engine.model.TripCalculationResult;
import com.groupsettle.engine.split.EqualSplitStrategy;
import com.groupsettle.engine.split.PercentageSplitStrategy;
import java.util.List;
import org.junit.jupiter.api.Test;

class TripSessionManagerTest {

    private final EqualSplitStrategy equalSplit = new EqualSplitStrategy();
    private final PercentageSplitStrategy percentageSplit = new PercentageSplitStrategy();

    @Test
    void supportsEditDeleteUndoAndAuditQueueAndMarkPaid() {
        List<Member> members = List.of(
                Member.active("A", "Alice"),
                Member.active("B", "Bob"),
                Member.active("C", "Charlie"));

        TripSessionManager manager = new TripSessionManager(members);

        Expense hotel = new Expense(
                "exp-1", "Hotel", 30000L, SplitType.EQUAL,
                List.of(new ExpensePayer("A", 30000L)),
                equalSplit.calculateShares(30000L, List.of("A", "B", "C"), List.of()));
        manager.addExpense(hotel, "Alice");

        Expense dinner = new Expense(
                "exp-2", "Dinner", 10000L, SplitType.PERCENTAGE,
                List.of(new ExpensePayer("B", 10000L)),
                percentageSplit.calculateShares(10000L, List.of("A", "B"), List.of(6000L, 4000L)));
        TripCalculationResult afterAdd = manager.addExpense(dinner, "Bob");
        assertEquals(40000L, afterAdd.totalExpenditurePaise());

        // Edit dinner to 20000L
        Expense updatedDinner = new Expense(
                "exp-2", "Dinner", 20000L, SplitType.PERCENTAGE,
                List.of(new ExpensePayer("B", 20000L)),
                percentageSplit.calculateShares(20000L, List.of("A", "B"), List.of(5000L, 5000L)));
        TripCalculationResult afterEdit = manager.editExpense(updatedDinner, "Bob");
        assertEquals(50000L, afterEdit.totalExpenditurePaise());

        // Undo edit -> back to 40000L
        assertTrue(manager.canUndo());
        TripCalculationResult afterUndo = manager.undoLastChange("Bob");
        assertEquals(40000L, afterUndo.totalExpenditurePaise());

        // Delete dinner -> back to 30000L
        TripCalculationResult afterDelete = manager.deleteExpense("exp-2", "Alice");
        assertEquals(30000L, afterDelete.totalExpenditurePaise());

        // Mark one settlement as PAID without mutating source expenses
        SettlementTransfer transfer = afterDelete.transfers().get(0);
        manager.markSettlementPaid(transfer, "Bob");

        List<TripSessionManager.TrackedSettlement> tracked = manager.getTrackedSettlements();
        assertEquals(TripSessionManager.SettlementStatus.PAID, tracked.get(0).status());
        assertNotNull(tracked.get(0).paidAt());
        assertEquals(TripSessionManager.SettlementStatus.PENDING, tracked.get(1).status());
        assertEquals(1, manager.getExpenses().size());

        // Verify AuditQueue recorded all 6 events in FIFO order
        List<ActivityEvent> events = manager.drainAuditEvents();
        assertEquals(6, events.size());
        assertEquals(ActivityEvent.EventType.EXPENSE_ADDED, events.get(0).eventType());
        assertEquals(ActivityEvent.EventType.EXPENSE_ADDED, events.get(1).eventType());
        assertEquals(ActivityEvent.EventType.EXPENSE_EDITED, events.get(2).eventType());
        assertEquals(ActivityEvent.EventType.EXPENSE_UNDONE, events.get(3).eventType());
        assertEquals(ActivityEvent.EventType.EXPENSE_DELETED, events.get(4).eventType());
        assertEquals(ActivityEvent.EventType.SETTLEMENT_MARKED_PAID, events.get(5).eventType());
        assertFalse(manager.drainAuditEvents().iterator().hasNext());
    }

    @Test
    void sortsExpensesAndFindsByBinarySearch() {
        Expense e1 = new Expense("e1", "Tea", 5000L, SplitType.EQUAL,
                List.of(new ExpensePayer("A", 5000L)),
                equalSplit.calculateShares(5000L, List.of("A", "B"), List.of()));
        Expense e2 = new Expense("e2", "Cab", 25000L, SplitType.EQUAL,
                List.of(new ExpensePayer("A", 25000L)),
                equalSplit.calculateShares(25000L, List.of("A", "B"), List.of()));
        Expense e3 = new Expense("e3", "Snacks", 12000L, SplitType.EQUAL,
                List.of(new ExpensePayer("B", 12000L)),
                equalSplit.calculateShares(12000L, List.of("A", "B"), List.of()));

        List<Expense> sorted = ExpenseSorterAndSearcher.sortByAmountAscending(List.of(e2, e3, e1));
        assertEquals(List.of(e1, e3, e2), sorted);
        assertEquals(1, ExpenseSorterAndSearcher.binarySearchByAmount(sorted, 12000L));
        assertEquals(-1, ExpenseSorterAndSearcher.binarySearchByAmount(sorted, 99999L));
    }
}
