package com.groupsettle.web.service;

import com.groupsettle.engine.exception.InvalidSplitException;
import com.groupsettle.engine.model.ActivityEvent;
import com.groupsettle.engine.model.Expense;
import com.groupsettle.engine.model.ExpensePayer;
import com.groupsettle.engine.model.ExpenseShare;
import com.groupsettle.engine.model.Member;
import com.groupsettle.engine.model.SettlementTransfer;
import com.groupsettle.engine.model.SplitType;
import com.groupsettle.engine.model.TripCalculationResult;
import com.groupsettle.engine.service.TripEngine;
import com.groupsettle.engine.split.EqualSplitStrategy;
import com.groupsettle.engine.split.ExactSplitStrategy;
import com.groupsettle.engine.split.PercentageSplitStrategy;
import com.groupsettle.engine.split.SplitStrategy;
import com.groupsettle.web.controller.GlobalExceptionHandler.ResourceNotFoundException;
import com.groupsettle.web.dto.TripDtos.AddMemberRequest;
import com.groupsettle.web.dto.TripDtos.CreateTripRequest;
import com.groupsettle.web.dto.TripDtos.ExpenseRequest;
import com.groupsettle.web.dto.TripDtos.ExpenseView;
import com.groupsettle.web.dto.TripDtos.InviteTokenResponse;
import com.groupsettle.web.dto.TripDtos.JoinTripRequest;
import com.groupsettle.web.dto.TripDtos.JoinTripResponse;
import com.groupsettle.web.dto.TripDtos.MarkPaidRequest;
import com.groupsettle.web.dto.TripDtos.PayerInput;
import com.groupsettle.web.dto.TripDtos.SettlementView;
import com.groupsettle.web.dto.TripDtos.TripDashboardResponse;
import com.groupsettle.web.dto.TripDtos.TripSummary;
import com.groupsettle.web.dto.TripDtos.UpdateTripRequest;
import com.groupsettle.web.repository.TripRepository;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TripService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final TripRepository repository;
    private final TripEngine tripEngine;
    private final EqualSplitStrategy equalSplit;
    private final ExactSplitStrategy exactSplit;
    private final PercentageSplitStrategy percentageSplit;

    public TripService(
            TripRepository repository,
            TripEngine tripEngine,
            EqualSplitStrategy equalSplit,
            ExactSplitStrategy exactSplit,
            PercentageSplitStrategy percentageSplit) {
        this.repository = repository;
        this.tripEngine = tripEngine;
        this.equalSplit = equalSplit;
        this.exactSplit = exactSplit;
        this.percentageSplit = percentageSplit;
    }

    @Transactional
    public TripDashboardResponse createTrip(CreateTripRequest request) {
        if (request == null || request.name() == null || request.name().isBlank()) {
            throw new IllegalArgumentException("Trip name must not be blank");
        }
        String creatorName = (request.creatorName() == null || request.creatorName().isBlank())
                ? "Organizer"
                : request.creatorName().trim();

        String tripId = UUID.randomUUID().toString();
        Instant now = Instant.now();
        repository.insertTrip(tripId, request.name().trim(), "INR", "ACTIVE", now);

        String token = generateSecureToken();
        repository.insertInviteToken(token, tripId, now);

        repository.insertMember(UUID.randomUUID().toString(), tripId, creatorName, true, now);
        if (request.initialMemberNames() != null) {
            for (String rawName : request.initialMemberNames()) {
                if (rawName != null && !rawName.isBlank() && !rawName.trim().equalsIgnoreCase(creatorName)) {
                    repository.insertMember(UUID.randomUUID().toString(), tripId, rawName.trim(), true, Instant.now());
                }
            }
        }
        return getDashboard(tripId);
    }

    public TripDashboardResponse getDashboard(String tripId) {
        TripSummary trip = repository.findTripById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip not found: " + tripId));
        List<Member> members = repository.findMembersByTripId(tripId);
        List<Expense> domainExpenses = repository.findDomainExpensesByTripId(tripId);
        List<ExpenseView> expenseViews = repository.findExpenseViewsByTripId(tripId);

        TripCalculationResult calc = tripEngine.calculateTrip(members, domainExpenses);
        Map<String, Instant> paidMap = repository.findPaidSettlementsByTripId(tripId);

        List<SettlementView> settlements = calc.transfers().stream()
                .map(t -> {
                    String key = t.fromMemberId() + "->" + t.toMemberId() + ":" + t.amountPaise();
                    Instant paidAt = paidMap.get(key);
                    return new SettlementView(
                            t.fromMemberId(),
                            t.toMemberId(),
                            t.amountPaise(),
                            paidAt != null ? "PAID" : "PENDING",
                            paidAt);
                })
                .toList();

        List<ActivityEvent> activity = repository.findActivityEventsByTripId(tripId);
        return new TripDashboardResponse(
                trip,
                calc.totalExpenditurePaise(),
                members,
                calc.balances(),
                settlements,
                expenseViews,
                activity);
    }

    @Transactional
    public TripDashboardResponse updateTrip(String tripId, UpdateTripRequest request) {
        TripSummary existing = repository.findTripById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip not found: " + tripId));
        String newName = (request.name() != null && !request.name().isBlank()) ? request.name().trim() : existing.name();
        String newStatus = (request.status() != null && !request.status().isBlank()) ? request.status().trim() : existing.status();
        repository.updateTrip(tripId, newName, newStatus);
        return getDashboard(tripId);
    }

    @Transactional
    public void deleteTrip(String tripId) {
        repository.findTripById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip not found: " + tripId));
        repository.deleteTrip(tripId);
    }

    @Transactional
    public TripDashboardResponse addMember(String tripId, AddMemberRequest request) {
        repository.findTripById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip not found: " + tripId));
        if (request == null || request.displayName() == null || request.displayName().isBlank()) {
            throw new IllegalArgumentException("Member displayName must not be blank");
        }
        String memberId = UUID.randomUUID().toString();
        String name = request.displayName().trim();
        repository.insertMember(memberId, tripId, name, true, Instant.now());
        recordActivity(tripId, name, ActivityEvent.EventType.MEMBER_ADDED, memberId, "Joined/added member: " + name);
        return getDashboard(tripId);
    }

    @Transactional
    public void removeOrDeactivateMember(String memberId) {
        String tripId = repository.findTripIdByMemberId(memberId)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found: " + memberId));
        repository.setMemberActive(memberId, false);
        // Ensure active expenses remain valid if member is deactivated
        List<Member> members = repository.findMembersByTripId(tripId);
        List<Expense> expenses = repository.findDomainExpensesByTripId(tripId);
        tripEngine.calculateTrip(members, expenses);
    }

    @Transactional
    public TripDashboardResponse addExpense(String tripId, ExpenseRequest request) {
        repository.findTripById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip not found: " + tripId));

        Expense prepared = buildValidatedDomainExpense(UUID.randomUUID().toString(), tripId, request, true);
        String category = normalizeCategory(request.category());
        repository.insertExpense(
                prepared.id(), tripId, prepared.description(), category,
                prepared.totalAmountPaise(), prepared.splitType(), Instant.now(),
                prepared.payers(), prepared.shares());
        recordActivity(tripId, normalizeActor(request.actor()), ActivityEvent.EventType.EXPENSE_ADDED,
                prepared.id(), "Added: " + prepared.description() + " (" + formatRupees(prepared.totalAmountPaise()) + ")");
        return getDashboard(tripId);
    }

    @Transactional
    public TripDashboardResponse editExpense(String expenseId, ExpenseRequest request) {
        String tripId = repository.findTripIdByExpenseId(expenseId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found: " + expenseId));

        Expense prepared = buildValidatedDomainExpense(expenseId, tripId, request, false);
        String category = normalizeCategory(request.category());
        repository.updateExpense(
                expenseId, prepared.description(), category,
                prepared.totalAmountPaise(), prepared.splitType(),
                prepared.payers(), prepared.shares());
        recordActivity(tripId, normalizeActor(request.actor()), ActivityEvent.EventType.EXPENSE_EDITED,
                expenseId, "Edited: " + prepared.description() + " (" + formatRupees(prepared.totalAmountPaise()) + ")");
        return getDashboard(tripId);
    }

    @Transactional
    public TripDashboardResponse deleteExpense(String expenseId, String actor) {
        String tripId = repository.findTripIdByExpenseId(expenseId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found: " + expenseId));
        String summary = repository.findExpenseViewsByTripId(tripId).stream()
                .filter(e -> e.id().equals(expenseId))
                .findFirst()
                .map(e -> "Deleted: " + e.description() + " (" + formatRupees(e.totalAmountPaise()) + ")")
                .orElse("Deleted expense");
        repository.deleteExpense(expenseId);
        recordActivity(tripId, normalizeActor(actor), ActivityEvent.EventType.EXPENSE_DELETED,
                expenseId, summary);
        return getDashboard(tripId);
    }

    @Transactional
    public TripDashboardResponse markSettlementPaid(String tripId, MarkPaidRequest request) {
        TripDashboardResponse dashboard = getDashboard(tripId);
        SettlementTransfer target = new SettlementTransfer(
                request.fromMemberId(), request.toMemberId(), request.amountPaise());

        boolean exists = dashboard.settlements().stream()
                .anyMatch(s -> s.fromMemberId().equals(target.fromMemberId())
                        && s.toMemberId().equals(target.toMemberId())
                        && s.amountPaise() == target.amountPaise());
        if (!exists) {
            throw new InvalidSplitException("Settlement instruction not found in current trip plan");
        }

        String fromName = dashboard.members().stream()
                .filter(m -> m.id().equals(target.fromMemberId()))
                .map(Member::displayName)
                .findFirst()
                .orElse(target.fromMemberId());
        String toName = dashboard.members().stream()
                .filter(m -> m.id().equals(target.toMemberId()))
                .map(Member::displayName)
                .findFirst()
                .orElse(target.toMemberId());

        repository.upsertSettlementPaid(
                tripId, target.fromMemberId(), target.toMemberId(), target.amountPaise(), Instant.now());
        recordActivity(tripId, normalizeActor(request.actor()), ActivityEvent.EventType.SETTLEMENT_MARKED_PAID,
                target.fromMemberId() + "->" + target.toMemberId(),
                "Paid: " + fromName + " -> " + toName + " (" + formatRupees(target.amountPaise()) + ")");
        return getDashboard(tripId);
    }

    @Transactional
    public InviteTokenResponse regenerateInviteToken(String tripId) {
        repository.findTripById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip not found: " + tripId));
        repository.revokeAllInviteTokens(tripId);
        String token = generateSecureToken();
        repository.insertInviteToken(token, tripId, Instant.now());
        return new InviteTokenResponse(token, "/join/" + token);
    }

    @Transactional
    public JoinTripResponse joinByInviteToken(String token, JoinTripRequest request) {
        String tripId = repository.findTripIdByActiveToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("Invite link is invalid or has been revoked"));
        TripSummary trip = repository.findTripById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip not found: " + tripId));

        if (request == null || request.displayName() == null || request.displayName().isBlank()) {
            throw new IllegalArgumentException("Display name is required to join");
        }
        String cleanName = request.displayName().trim();
        List<Member> existing = repository.findMembersByTripId(tripId);
        for (Member m : existing) {
            if (m.active() && m.displayName().equalsIgnoreCase(cleanName)) {
                return new JoinTripResponse(tripId, trip.name(), m);
            }
        }
        String memberId = UUID.randomUUID().toString();
        repository.insertMember(memberId, tripId, cleanName, true, Instant.now());
        return new JoinTripResponse(tripId, trip.name(), Member.active(memberId, cleanName));
    }

    private Expense buildValidatedDomainExpense(String expenseId, String tripId, ExpenseRequest request, boolean isAdd) {
        if (request == null) {
            throw new IllegalArgumentException("Expense request must not be null");
        }
        SplitType splitType = request.splitType() != null ? request.splitType() : SplitType.EQUAL;
        SplitStrategy strategy = switch (splitType) {
            case EQUAL -> equalSplit;
            case EXACT -> exactSplit;
            case PERCENTAGE -> percentageSplit;
        };

        List<ExpenseShare> shares = strategy.calculateShares(
                request.totalAmountPaise(),
                request.participantIds(),
                request.splitInputs() != null ? request.splitInputs() : List.of());

        List<PayerInput> payerInputs = request.payers() != null ? request.payers() : List.of();
        List<ExpensePayer> payers = payerInputs.stream()
                .map(p -> new ExpensePayer(p.memberId(), p.amountPaise()))
                .toList();

        Expense candidate = new Expense(
                expenseId,
                request.description(),
                request.totalAmountPaise(),
                splitType,
                payers,
                shares);

        List<Member> members = repository.findMembersByTripId(tripId);
        List<Expense> existingExpenses = new ArrayList<>(repository.findDomainExpensesByTripId(tripId));
        if (isAdd) {
            existingExpenses.add(candidate);
        } else {
            existingExpenses.replaceAll(e -> e.id().equals(expenseId) ? candidate : e);
        }
        tripEngine.calculateTrip(members, existingExpenses);
        return candidate;
    }

    private void recordActivity(String tripId, String actor, ActivityEvent.EventType type, String entityId, String summary) {
        repository.insertActivityEvent(tripId, new ActivityEvent(
                UUID.randomUUID().toString(), actor, type, entityId, summary, Instant.now()));
    }

    private String normalizeCategory(String category) {
        return (category == null || category.isBlank()) ? "General" : category.trim();
    }

    private String normalizeActor(String actor) {
        return (actor == null || actor.isBlank()) ? "Member" : actor.trim();
    }

    private String formatRupees(long paise) {
        long whole = paise / 100;
        long frac = Math.abs(paise % 100);
        return String.format("₹%d.%02d", whole, frac);
    }

    private String generateSecureToken() {
        byte[] bytes = new byte[18];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
