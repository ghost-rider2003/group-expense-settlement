package com.groupsettle.engine.split;

import com.groupsettle.engine.exception.InvalidAmountException;
import com.groupsettle.engine.exception.InvalidSplitException;
import com.groupsettle.engine.model.ExpenseShare;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Splits an expense by integer basis points (100% = 10,000 bps, e.g., 33.33% = 3333 bps).
 * Uses Largest Remainder (Hamilton) deterministic rounding so sum(shares) == totalAmountPaise.
 */
public class PercentageSplitStrategy implements SplitStrategy {

    public static final long TOTAL_BASIS_POINTS = 10_000L;

    private record ShareAllocation(String memberId, long basePaise, long remainderNumerator) {
    }

    @Override
    public List<ExpenseShare> calculateShares(long totalAmountPaise, List<String> participantIds, List<Long> basisPoints) {
        if (totalAmountPaise <= 0) {
            throw new InvalidAmountException("Expense total must be positive: " + totalAmountPaise);
        }
        if (participantIds == null || participantIds.isEmpty()) {
            throw new InvalidSplitException("At least one participant is required for percentage split");
        }
        if (basisPoints == null || basisPoints.size() != participantIds.size()) {
            throw new InvalidSplitException("Percentage basis points count must match participants count");
        }

        Set<String> seen = new HashSet<>();
        long bpsSum = 0L;
        List<ShareAllocation> allocations = new ArrayList<>(participantIds.size());
        BigInteger totalBig = BigInteger.valueOf(totalAmountPaise);
        BigInteger bpsTotalBig = BigInteger.valueOf(TOTAL_BASIS_POINTS);

        long allocatedSum = 0L;
        for (int i = 0; i < participantIds.size(); i++) {
            String id = participantIds.get(i);
            Long bps = basisPoints.get(i);
            if (id == null || id.isBlank()) {
                throw new InvalidSplitException("Participant id must not be blank");
            }
            if (!seen.add(id)) {
                throw new InvalidSplitException("Duplicate participant in percentage split: " + id);
            }
            if (bps == null || bps < 0) {
                throw new InvalidSplitException("Percentage cannot be negative for member: " + id);
            }
            bpsSum = Math.addExact(bpsSum, bps);

            BigInteger[] divRem = totalBig.multiply(BigInteger.valueOf(bps)).divideAndRemainder(bpsTotalBig);
            long basePaise = divRem[0].longValueExact();
            long remNum = divRem[1].longValueExact();
            allocatedSum = Math.addExact(allocatedSum, basePaise);
            allocations.add(new ShareAllocation(id, basePaise, remNum));
        }

        if (bpsSum != TOTAL_BASIS_POINTS) {
            throw new InvalidSplitException(
                    "Percentage basis points must total 10000 (100.00%), got: " + bpsSum);
        }

        long leftoverPaise = Math.subtractExact(totalAmountPaise, allocatedSum);
        if (leftoverPaise > 0) {
            // Sort by largest remainder descending, tie-break by memberId ascending
            List<ShareAllocation> ranked = new ArrayList<>(allocations);
            ranked.sort(Comparator.comparingLong(ShareAllocation::remainderNumerator).reversed()
                    .thenComparing(ShareAllocation::memberId));

            Set<String> bonusReceivers = new HashSet<>();
            for (int i = 0; i < leftoverPaise; i++) {
                bonusReceivers.add(ranked.get(i).memberId());
            }

            List<ExpenseShare> shares = new ArrayList<>(allocations.size());
            for (ShareAllocation a : allocations) {
                long finalPaise = a.basePaise() + (bonusReceivers.contains(a.memberId()) ? 1L : 0L);
                shares.add(new ExpenseShare(a.memberId(), finalPaise));
            }
            shares.sort(Comparator.comparing(ExpenseShare::memberId));
            return List.copyOf(shares);
        }

        return allocations.stream()
                .map(a -> new ExpenseShare(a.memberId(), a.basePaise()))
                .sorted(Comparator.comparing(ExpenseShare::memberId))
                .toList();
    }
}
