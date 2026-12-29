package com.groupsettle.engine.model;

/**
 * Derived balance summary for a trip member: netBalancePaise = totalPaidPaise - totalSharePaise.
 */
public record MemberBalance(
        String memberId,
        long totalPaidPaise,
        long totalSharePaise,
        long netBalancePaise) {
}
