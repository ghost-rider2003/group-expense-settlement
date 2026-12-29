package com.groupsettle.web.dto;

import com.groupsettle.engine.model.ActivityEvent;
import com.groupsettle.engine.model.Member;
import com.groupsettle.engine.model.MemberBalance;
import com.groupsettle.engine.model.SplitType;
import java.time.Instant;
import java.util.List;

/**
 * Request and response DTOs for the REST API.
 * All monetary fields use integer paise (long).
 */
public final class TripDtos {

    private TripDtos() {
    }

    public record CreateTripRequest(
            String name,
            String creatorName,
            List<String> initialMemberNames) {
    }

    public record UpdateTripRequest(String name, String status) {
    }

    public record AddMemberRequest(String displayName) {
    }

    public record JoinTripRequest(String displayName) {
    }

    public record PayerInput(String memberId, long amountPaise) {
    }

    public record ExpenseRequest(
            String description,
            String category,
            long totalAmountPaise,
            SplitType splitType,
            List<PayerInput> payers,
            List<String> participantIds,
            List<Long> splitInputs,
            String actor) {
    }

    public record MarkPaidRequest(
            String fromMemberId,
            String toMemberId,
            long amountPaise,
            String actor) {
    }

    public record TripSummary(
            String id,
            String name,
            String currency,
            String status,
            String activeInviteToken,
            Instant createdAt) {
    }

    public record ExpenseView(
            String id,
            String description,
            String category,
            long totalAmountPaise,
            SplitType splitType,
            List<PayerInput> payers,
            List<PayerInput> shares,
            Instant createdAt) {
    }

    public record SettlementView(
            String fromMemberId,
            String toMemberId,
            long amountPaise,
            String status,
            Instant paidAt) {
    }

    public record TripDashboardResponse(
            TripSummary trip,
            long totalExpenditurePaise,
            List<Member> members,
            List<MemberBalance> balances,
            List<SettlementView> settlements,
            List<ExpenseView> expenses,
            List<ActivityEvent> activity) {
    }

    public record JoinTripResponse(
            String tripId,
            String tripName,
            Member member) {
    }

    public record InviteTokenResponse(String token, String joinPath) {
    }
}
