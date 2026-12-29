package com.groupsettle.engine.service;

import com.groupsettle.engine.ds.AuditQueue;
import com.groupsettle.engine.ds.UndoStack;
import com.groupsettle.engine.exception.InvalidSplitException;
import com.groupsettle.engine.model.ActivityEvent;
import com.groupsettle.engine.model.Expense;
import com.groupsettle.engine.model.Member;
import com.groupsettle.engine.model.SettlementTransfer;
import com.groupsettle.engine.model.TripCalculationResult;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Stateful V1 Trip Session Manager supporting add/edit/delete expenses with full recalculation,
 * LIFO UndoStack, FIFO AuditQueue, and PENDING/PAID settlement tracking without mutating source expenses.
 */
public class TripSessionManager {

    public enum SettlementStatus {
        PENDING,
        PAID
    }

    public record TrackedSettlement(
            SettlementTransfer transfer,
            SettlementStatus status,
            Instant paidAt) {
    }

    private final List<Member> members = new ArrayList<>();
    private final List<Expense> expenses = new ArrayList<>();
    private final UndoStack<List<Expense>> undoStack = new UndoStack<>();
    private final AuditQueue<ActivityEvent> auditQueue = new AuditQueue<>();
    private final Map<String, Instant> paidTimestampsByKey = new HashMap<>();
    private final TripEngine tripEngine;

    public TripSessionManager(List<Member> initialMembers) {
        this(initialMembers, new TripEngine());
    }

    public TripSessionManager(List<Member> initialMembers, TripEngine tripEngine) {
        this.tripEngine = Objects.requireNonNull(tripEngine, "tripEngine must not be null");
        this.members.addAll(Objects.requireNonNull(initialMembers, "initialMembers must not be null"));
    }

    public TripCalculationResult addExpense(Expense expense, String actor) {
        Objects.requireNonNull(expense, "expense must not be null");
        for (Expense existing : expenses) {
            if (existing.id().equals(expense.id())) {
                throw new InvalidSplitException("Duplicate expense id: " + expense.id());
            }
        }
        List<Expense> candidate = new ArrayList<>(expenses);
        candidate.add(expense);
        TripCalculationResult result = tripEngine.calculateTrip(members, candidate);

        undoStack.push(List.copyOf(expenses));
        expenses.clear();
        expenses.addAll(candidate);
        paidTimestampsByKey.clear();
        recordEvent(actor, ActivityEvent.EventType.EXPENSE_ADDED, expense.id(), "Added: " + expense.description());
        return result;
    }

    public TripCalculationResult editExpense(Expense updatedExpense, String actor) {
        Objects.requireNonNull(updatedExpense, "updatedExpense must not be null");
        int idx = indexOfExpense(updatedExpense.id());
        if (idx < 0) {
            throw new InvalidSplitException("Expense not found for edit: " + updatedExpense.id());
        }
        List<Expense> candidate = new ArrayList<>(expenses);
        candidate.set(idx, updatedExpense);
        TripCalculationResult result = tripEngine.calculateTrip(members, candidate);

        undoStack.push(List.copyOf(expenses));
        expenses.clear();
        expenses.addAll(candidate);
        paidTimestampsByKey.clear();
        recordEvent(actor, ActivityEvent.EventType.EXPENSE_EDITED, updatedExpense.id(), "Edited: " + updatedExpense.description());
        return result;
    }

    public TripCalculationResult deleteExpense(String expenseId, String actor) {
        int idx = indexOfExpense(expenseId);
        if (idx < 0) {
            throw new InvalidSplitException("Expense not found for delete: " + expenseId);
        }
        List<Expense> candidate = new ArrayList<>(expenses);
        Expense removed = candidate.remove(idx);
        TripCalculationResult result = tripEngine.calculateTrip(members, candidate);

        undoStack.push(List.copyOf(expenses));
        expenses.clear();
        expenses.addAll(candidate);
        paidTimestampsByKey.clear();
        recordEvent(actor, ActivityEvent.EventType.EXPENSE_DELETED, expenseId, "Deleted: " + removed.description());
        return result;
    }

    public TripCalculationResult undoLastChange(String actor) {
        List<Expense> previousState = undoStack.pop();
        expenses.clear();
        expenses.addAll(previousState);
        paidTimestampsByKey.clear();
        recordEvent(actor, ActivityEvent.EventType.EXPENSE_UNDONE, "undo", "Undid last expense change");
        return tripEngine.calculateTrip(members, expenses);
    }

    public List<TrackedSettlement> getTrackedSettlements() {
        TripCalculationResult result = tripEngine.calculateTrip(members, expenses);
        List<TrackedSettlement> tracked = new ArrayList<>(result.transfers().size());
        for (SettlementTransfer t : result.transfers()) {
            Instant paidAt = paidTimestampsByKey.get(settlementKey(t));
            SettlementStatus status = paidAt != null ? SettlementStatus.PAID : SettlementStatus.PENDING;
            tracked.add(new TrackedSettlement(t, status, paidAt));
        }
        return List.copyOf(tracked);
    }

    public void markSettlementPaid(SettlementTransfer transfer, String actor) {
        Objects.requireNonNull(transfer, "transfer must not be null");
        TripCalculationResult result = tripEngine.calculateTrip(members, expenses);
        if (!result.transfers().contains(transfer)) {
            throw new InvalidSplitException("Settlement transfer does not exist in current plan: " + transfer);
        }
        String key = settlementKey(transfer);
        paidTimestampsByKey.putIfAbsent(key, Instant.now());
        recordEvent(
                actor,
                ActivityEvent.EventType.SETTLEMENT_MARKED_PAID,
                key,
                transfer.fromMemberId() + " -> " + transfer.toMemberId() + " (" + transfer.amountPaise() + " paise)");
    }

    public List<Expense> getExpenses() {
        return List.copyOf(expenses);
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public List<ActivityEvent> drainAuditEvents() {
        return auditQueue.drainAll();
    }

    private int indexOfExpense(String expenseId) {
        for (int i = 0; i < expenses.size(); i++) {
            if (expenses.get(i).id().equals(expenseId)) {
                return i;
            }
        }
        return -1;
    }

    private String settlementKey(SettlementTransfer t) {
        return t.fromMemberId() + "->" + t.toMemberId() + ":" + t.amountPaise();
    }

    private void recordEvent(String actor, ActivityEvent.EventType type, String entityId, String summary) {
        auditQueue.enqueue(new ActivityEvent(
                UUID.randomUUID().toString(),
                actor,
                type,
                entityId,
                summary,
                Instant.now()));
    }
}
