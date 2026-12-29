package com.groupsettle.web.repository;

import com.groupsettle.engine.model.ActivityEvent;
import com.groupsettle.engine.model.Expense;
import com.groupsettle.engine.model.ExpensePayer;
import com.groupsettle.engine.model.ExpenseShare;
import com.groupsettle.engine.model.Member;
import com.groupsettle.engine.model.SplitType;
import com.groupsettle.web.dto.TripDtos.ExpenseView;
import com.groupsettle.web.dto.TripDtos.PayerInput;
import com.groupsettle.web.dto.TripDtos.TripSummary;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/**
 * Spring JDBC Repository (MCA12 Module 5) using JdbcTemplate, PreparedStatement parameters, and RowMapper.
 */
@Repository
public class TripRepository {

    private final JdbcTemplate jdbcTemplate;

    public TripRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private static final RowMapper<Member> MEMBER_ROW_MAPPER = (rs, rowNum) -> new Member(
            rs.getString("id"),
            rs.getString("display_name"),
            rs.getBoolean("active"));

    public void insertTrip(String id, String name, String currency, String status, Instant createdAt) {
        jdbcTemplate.update(
                "INSERT INTO trips (id, name, currency, status, created_at) VALUES (?, ?, ?, ?, ?)",
                id, name, currency, status, Timestamp.from(createdAt));
    }

    public Optional<TripSummary> findTripById(String tripId) {
        List<TripSummary> rows = jdbcTemplate.query(
                "SELECT t.id, t.name, t.currency, t.status, t.created_at, "
                        + "(SELECT it.token FROM invite_tokens it WHERE it.trip_id = t.id AND it.revoked = FALSE "
                        + "ORDER BY it.created_at DESC LIMIT 1) AS active_token "
                        + "FROM trips t WHERE t.id = ?",
                (rs, rowNum) -> new TripSummary(
                        rs.getString("id"),
                        rs.getString("name"),
                        rs.getString("currency"),
                        rs.getString("status"),
                        rs.getString("active_token"),
                        rs.getTimestamp("created_at").toInstant()),
                tripId);
        return rows.stream().findFirst();
    }

    public void updateTrip(String tripId, String name, String status) {
        jdbcTemplate.update("UPDATE trips SET name = ?, status = ? WHERE id = ?", name, status, tripId);
    }

    public void deleteTrip(String tripId) {
        jdbcTemplate.update("DELETE FROM trips WHERE id = ?", tripId);
    }

    public void revokeAllInviteTokens(String tripId) {
        jdbcTemplate.update("UPDATE invite_tokens SET revoked = TRUE WHERE trip_id = ?", tripId);
    }

    public void insertInviteToken(String token, String tripId, Instant createdAt) {
        jdbcTemplate.update(
                "INSERT INTO invite_tokens (token, trip_id, revoked, created_at) VALUES (?, ?, FALSE, ?)",
                token, tripId, Timestamp.from(createdAt));
    }

    public Optional<String> findTripIdByActiveToken(String token) {
        List<String> rows = jdbcTemplate.query(
                "SELECT trip_id FROM invite_tokens WHERE token = ? AND revoked = FALSE",
                (rs, rowNum) -> rs.getString("trip_id"),
                token);
        return rows.stream().findFirst();
    }

    public void insertMember(String id, String tripId, String displayName, boolean active, Instant createdAt) {
        jdbcTemplate.update(
                "INSERT INTO members (id, trip_id, display_name, active, created_at) VALUES (?, ?, ?, ?, ?)",
                id, tripId, displayName, active, Timestamp.from(createdAt));
    }

    public List<Member> findMembersByTripId(String tripId) {
        return jdbcTemplate.query(
                "SELECT id, display_name, active FROM members WHERE trip_id = ? ORDER BY created_at ASC, id ASC",
                MEMBER_ROW_MAPPER,
                tripId);
    }

    public Optional<String> findTripIdByMemberId(String memberId) {
        List<String> rows = jdbcTemplate.query(
                "SELECT trip_id FROM members WHERE id = ?",
                (rs, rowNum) -> rs.getString("trip_id"),
                memberId);
        return rows.stream().findFirst();
    }

    public void setMemberActive(String memberId, boolean active) {
        jdbcTemplate.update("UPDATE members SET active = ? WHERE id = ?", active, memberId);
    }

    public void insertExpense(String id, String tripId, String description, String category,
                              long totalAmountPaise, SplitType splitType, Instant createdAt,
                              List<ExpensePayer> payers, List<ExpenseShare> shares) {
        jdbcTemplate.update(
                "INSERT INTO expenses (id, trip_id, description, category, total_amount_paise, split_type, created_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                id, tripId, description, category, totalAmountPaise, splitType.name(), Timestamp.from(createdAt));

        for (ExpensePayer p : payers) {
            jdbcTemplate.update(
                    "INSERT INTO expense_payers (expense_id, member_id, amount_paise) VALUES (?, ?, ?)",
                    id, p.memberId(), p.amountPaise());
        }
        for (ExpenseShare s : shares) {
            jdbcTemplate.update(
                    "INSERT INTO expense_shares (expense_id, member_id, amount_paise) VALUES (?, ?, ?)",
                    id, s.memberId(), s.amountPaise());
        }
    }

    public void updateExpense(String expenseId, String description, String category,
                              long totalAmountPaise, SplitType splitType,
                              List<ExpensePayer> payers, List<ExpenseShare> shares) {
        jdbcTemplate.update(
                "UPDATE expenses SET description = ?, category = ?, total_amount_paise = ?, split_type = ? WHERE id = ?",
                description, category, totalAmountPaise, splitType.name(), expenseId);
        jdbcTemplate.update("DELETE FROM expense_payers WHERE expense_id = ?", expenseId);
        jdbcTemplate.update("DELETE FROM expense_shares WHERE expense_id = ?", expenseId);

        for (ExpensePayer p : payers) {
            jdbcTemplate.update(
                    "INSERT INTO expense_payers (expense_id, member_id, amount_paise) VALUES (?, ?, ?)",
                    expenseId, p.memberId(), p.amountPaise());
        }
        for (ExpenseShare s : shares) {
            jdbcTemplate.update(
                    "INSERT INTO expense_shares (expense_id, member_id, amount_paise) VALUES (?, ?, ?)",
                    expenseId, s.memberId(), s.amountPaise());
        }
    }

    public Optional<String> findTripIdByExpenseId(String expenseId) {
        List<String> rows = jdbcTemplate.query(
                "SELECT trip_id FROM expenses WHERE id = ?",
                (rs, rowNum) -> rs.getString("trip_id"),
                expenseId);
        return rows.stream().findFirst();
    }

    public void deleteExpense(String expenseId) {
        jdbcTemplate.update("DELETE FROM expenses WHERE id = ?", expenseId);
    }

    public List<Expense> findDomainExpensesByTripId(String tripId) {
        return findExpenseViewsByTripId(tripId).stream()
                .map(ev -> new Expense(
                        ev.id(),
                        ev.description(),
                        ev.totalAmountPaise(),
                        ev.splitType(),
                        ev.payers().stream().map(p -> new ExpensePayer(p.memberId(), p.amountPaise())).toList(),
                        ev.shares().stream().map(s -> new ExpenseShare(s.memberId(), s.amountPaise())).toList()))
                .toList();
    }

    public List<ExpenseView> findExpenseViewsByTripId(String tripId) {
        Map<String, List<PayerInput>> payersByExpense = new HashMap<>();
        jdbcTemplate.query(
                "SELECT ep.expense_id, ep.member_id, ep.amount_paise FROM expense_payers ep "
                        + "JOIN expenses e ON ep.expense_id = e.id WHERE e.trip_id = ?",
                rs -> {
                    payersByExpense
                            .computeIfAbsent(rs.getString("expense_id"), k -> new ArrayList<>())
                            .add(new PayerInput(rs.getString("member_id"), rs.getLong("amount_paise")));
                },
                tripId);

        Map<String, List<PayerInput>> sharesByExpense = new HashMap<>();
        jdbcTemplate.query(
                "SELECT es.expense_id, es.member_id, es.amount_paise FROM expense_shares es "
                        + "JOIN expenses e ON es.expense_id = e.id WHERE e.trip_id = ?",
                rs -> {
                    sharesByExpense
                            .computeIfAbsent(rs.getString("expense_id"), k -> new ArrayList<>())
                            .add(new PayerInput(rs.getString("member_id"), rs.getLong("amount_paise")));
                },
                tripId);

        return jdbcTemplate.query(
                "SELECT id, description, category, total_amount_paise, split_type, created_at "
                        + "FROM expenses WHERE trip_id = ? ORDER BY created_at DESC, id DESC",
                (rs, rowNum) -> {
                    String id = rs.getString("id");
                    return new ExpenseView(
                            id,
                            rs.getString("description"),
                            rs.getString("category"),
                            rs.getLong("total_amount_paise"),
                            SplitType.valueOf(rs.getString("split_type")),
                            List.copyOf(payersByExpense.getOrDefault(id, List.of())),
                            List.copyOf(sharesByExpense.getOrDefault(id, List.of())),
                            rs.getTimestamp("created_at").toInstant());
                },
                tripId);
    }

    public void clearSettlementPayments(String tripId) {
        jdbcTemplate.update("DELETE FROM settlement_payments WHERE trip_id = ?", tripId);
    }

    public void upsertSettlementPaid(String tripId, String fromMemberId, String toMemberId,
                                     long amountPaise, Instant paidAt) {
        int updated = jdbcTemplate.update(
                "UPDATE settlement_payments SET paid_at = ? "
                        + "WHERE trip_id = ? AND from_member_id = ? AND to_member_id = ? AND amount_paise = ?",
                Timestamp.from(paidAt), tripId, fromMemberId, toMemberId, amountPaise);
        if (updated == 0) {
            jdbcTemplate.update(
                    "INSERT INTO settlement_payments (trip_id, from_member_id, to_member_id, amount_paise, paid_at) "
                            + "VALUES (?, ?, ?, ?, ?)",
                    tripId, fromMemberId, toMemberId, amountPaise, Timestamp.from(paidAt));
        }
    }

    public Map<String, Instant> findPaidSettlementsByTripId(String tripId) {
        Map<String, Instant> paidMap = new HashMap<>();
        jdbcTemplate.query(
                "SELECT from_member_id, to_member_id, amount_paise, paid_at FROM settlement_payments WHERE trip_id = ?",
                rs -> {
                    String key = rs.getString("from_member_id") + "->"
                            + rs.getString("to_member_id") + ":" + rs.getLong("amount_paise");
                    paidMap.put(key, rs.getTimestamp("paid_at").toInstant());
                },
                tripId);
        return paidMap;
    }

    public void insertActivityEvent(String tripId, ActivityEvent event) {
        jdbcTemplate.update(
                "INSERT INTO activity_events (id, trip_id, actor, event_type, entity_id, summary, created_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                event.id(), tripId, event.actor(), event.eventType().name(),
                event.entityId(), event.summary(), Timestamp.from(event.timestamp()));
    }

    public List<ActivityEvent> findActivityEventsByTripId(String tripId) {
        return jdbcTemplate.query(
                "SELECT id, actor, event_type, entity_id, summary, created_at "
                        + "FROM activity_events WHERE trip_id = ? ORDER BY created_at DESC LIMIT 50",
                (rs, rowNum) -> new ActivityEvent(
                        rs.getString("id"),
                        rs.getString("actor"),
                        ActivityEvent.EventType.valueOf(rs.getString("event_type")),
                        rs.getString("entity_id"),
                        rs.getString("summary"),
                        rs.getTimestamp("created_at").toInstant()),
                tripId);
    }
}
