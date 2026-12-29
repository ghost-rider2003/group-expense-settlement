package com.groupsettle.engine.model;

import com.groupsettle.engine.ds.DebtGraph;
import java.util.List;
import java.util.Objects;

/**
 * Complete deterministic output of calculating a trip's expenses, balances, and settlement plan.
 */
public record TripCalculationResult(
        long totalExpenditurePaise,
        List<MemberBalance> balances,
        List<SettlementTransfer> transfers,
        DebtGraph debtGraph) {

    public TripCalculationResult {
        balances = List.copyOf(Objects.requireNonNull(balances, "balances must not be null"));
        transfers = List.copyOf(Objects.requireNonNull(transfers, "transfers must not be null"));
        Objects.requireNonNull(debtGraph, "debtGraph must not be null");
    }
}
