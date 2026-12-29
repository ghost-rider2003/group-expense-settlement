package com.groupsettle.web.controller;

import com.groupsettle.engine.model.ActivityEvent;
import com.groupsettle.engine.model.MemberBalance;
import com.groupsettle.web.dto.TripDtos.AddMemberRequest;
import com.groupsettle.web.dto.TripDtos.CreateTripRequest;
import com.groupsettle.web.dto.TripDtos.ExpenseRequest;
import com.groupsettle.web.dto.TripDtos.InviteTokenResponse;
import com.groupsettle.web.dto.TripDtos.JoinTripRequest;
import com.groupsettle.web.dto.TripDtos.JoinTripResponse;
import com.groupsettle.web.dto.TripDtos.MarkPaidRequest;
import com.groupsettle.web.dto.TripDtos.SettlementView;
import com.groupsettle.web.dto.TripDtos.TripDashboardResponse;
import com.groupsettle.web.dto.TripDtos.UpdateTripRequest;
import com.groupsettle.web.service.TripService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class TripController {

    private final TripService tripService;

    public TripController(TripService tripService) {
        this.tripService = tripService;
    }

    @PostMapping("/trips")
    @ResponseStatus(HttpStatus.CREATED)
    public TripDashboardResponse createTrip(@RequestBody CreateTripRequest request) {
        return tripService.createTrip(request);
    }

    @GetMapping("/trips/{tripId}")
    public TripDashboardResponse getTrip(@PathVariable String tripId) {
        return tripService.getDashboard(tripId);
    }

    @PatchMapping("/trips/{tripId}")
    public TripDashboardResponse updateTrip(@PathVariable String tripId, @RequestBody UpdateTripRequest request) {
        return tripService.updateTrip(tripId, request);
    }

    @DeleteMapping("/trips/{tripId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTrip(@PathVariable String tripId) {
        tripService.deleteTrip(tripId);
    }

    @PostMapping("/trips/{tripId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public TripDashboardResponse addMember(@PathVariable String tripId, @RequestBody AddMemberRequest request) {
        return tripService.addMember(tripId, request);
    }

    @DeleteMapping("/members/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@PathVariable String memberId) {
        tripService.removeOrDeactivateMember(memberId);
    }

    @PostMapping("/trips/{tripId}/expenses")
    @ResponseStatus(HttpStatus.CREATED)
    public TripDashboardResponse addExpense(@PathVariable String tripId, @RequestBody ExpenseRequest request) {
        return tripService.addExpense(tripId, request);
    }

    @PutMapping("/expenses/{expenseId}")
    public TripDashboardResponse editExpense(@PathVariable String expenseId, @RequestBody ExpenseRequest request) {
        return tripService.editExpense(expenseId, request);
    }

    @DeleteMapping("/expenses/{expenseId}")
    public TripDashboardResponse deleteExpense(
            @PathVariable String expenseId,
            @RequestParam(required = false, defaultValue = "Member") String actor) {
        return tripService.deleteExpense(expenseId, actor);
    }

    @GetMapping("/trips/{tripId}/balances")
    public List<MemberBalance> getBalances(@PathVariable String tripId) {
        return tripService.getDashboard(tripId).balances();
    }

    @GetMapping("/trips/{tripId}/settlement")
    public List<SettlementView> getSettlement(@PathVariable String tripId) {
        return tripService.getDashboard(tripId).settlements();
    }

    @PostMapping("/trips/{tripId}/settlements/mark-paid")
    public TripDashboardResponse markSettlementPaid(
            @PathVariable String tripId,
            @RequestBody MarkPaidRequest request) {
        return tripService.markSettlementPaid(tripId, request);
    }

    @PostMapping("/trips/{tripId}/invites")
    public InviteTokenResponse regenerateInvite(@PathVariable String tripId) {
        return tripService.regenerateInviteToken(tripId);
    }

    @PostMapping("/invites/{token}/join")
    public JoinTripResponse joinTrip(@PathVariable String token, @RequestBody JoinTripRequest request) {
        return tripService.joinByInviteToken(token, request);
    }

    @GetMapping("/trips/{tripId}/activity")
    public List<ActivityEvent> getActivity(@PathVariable String tripId) {
        return tripService.getDashboard(tripId).activity();
    }
}
