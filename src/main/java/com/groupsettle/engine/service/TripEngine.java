package com.groupsettle.engine.service;

import com.groupsettle.engine.model.Expense;
import com.groupsettle.engine.model.Member;
import com.groupsettle.engine.model.MemberBalance;
import com.groupsettle.engine.model.TripCalculationResult;
import java.util.List;
import java.util.Map;

/**
 * Facade orchestrating the Engine V0 pipeline:
 * Validate -> Calculate Balances -> Generate & Verify Settlement.
 */
public class TripEngine {

    private final ValidationEngine validationEngine;
    private final BalanceEngine balanceEngine;
    private final SettlementEngine settlementEngine;

    public TripEngine() {
        this(new ValidationEngine(), new BalanceEngine(), new SettlementEngine());
    }

    public TripEngine(
            ValidationEngine validationEngine,
            BalanceEngine balanceEngine,
            SettlementEngine settlementEngine) {
        this.validationEngine = validationEngine;
        this.balanceEngine = balanceEngine;
        this.settlementEngine = settlementEngine;
    }

    public TripCalculationResult calculateTrip(List<Member> members, List<Expense> expenses) {
        Map<String, Member> membersById = validationEngine.validateAndIndexMembers(members);
        long totalExpenditurePaise = 0L;
        for (Expense expense : expenses) {
            validationEngine.validateExpense(expense, membersById);
            totalExpenditurePaise = Math.addExact(totalExpenditurePaise, expense.totalAmountPaise());
        }

        List<MemberBalance> balances = balanceEngine.calculateBalances(members, expenses);
        SettlementEngine.SettlementOutcome outcome = settlementEngine.generateSettlement(balances);

        return new TripCalculationResult(
                totalExpenditurePaise,
                balances,
                outcome.transfers(),
                outcome.debtGraph());
    }
}
