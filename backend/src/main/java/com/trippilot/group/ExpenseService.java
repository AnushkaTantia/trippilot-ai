package com.trippilot.group;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trippilot.booking.CheckoutFinished;
import com.trippilot.booking.OwnBookingCancelled;
import com.trippilot.booking.OwnBookingChanged;
import com.trippilot.common.exception.TripNotFoundException;
import com.trippilot.group.Split.Transfer;
import com.trippilot.trip.entity.TripMember;
import com.trippilot.trip.repository.TripMemberRepository;
import com.trippilot.trip.service.TripAccess;

/** What the trip really cost, and who owes whom. */
@Service
public class ExpenseService {

    public record Expense(Long id, String title, BigDecimal amount, Long paidBy, String paidByName,
            boolean fromBooking) { }

    public record Payment(String from, String to, BigDecimal amount) { }

    public record Expenses(List<Expense> expenses, BigDecimal total, BigDecimal budget, List<Payment> settlement) { }

    private static final int MAX_TITLE = 150;

    private record Amount(Long userId, BigDecimal amount) { }

    private record Name(Long id, String name) { }

    private final JdbcClient jdbc;
    private final TripAccess access;
    private final TripMemberRepository members;
    private final Clock clock;

    public ExpenseService(JdbcClient jdbc, TripAccess access, TripMemberRepository members, Clock clock) {
        this.jdbc = jdbc;
        this.access = access;
        this.members = members;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Expenses list(String email, Long tripId) {
        access.requireMember(email, tripId);
        List<Expense> expenses = jdbc.sql("""
                SELECT e.id, e.title, e.amount, e.paid_by, COALESCE(p.first_name, u.email) AS paid_by_name,
                    e.checkout_id IS NOT NULL OR e.own_booking_id IS NOT NULL AS from_booking
                FROM trip_expenses e JOIN users u ON u.id = e.paid_by
                LEFT JOIN user_profiles p ON p.user_id = u.id WHERE e.trip_id = ? ORDER BY e.id DESC
                """).param(tripId).query(Expense.class).list();
        BigDecimal budget = jdbc.sql("SELECT estimated_budget FROM trips WHERE id = ?").param(tripId)
                .query((row, number) -> row.getBigDecimal(1)).list().getFirst();
        return new Expenses(expenses,
                expenses.stream().map(Expense::amount).reduce(BigDecimal.ZERO, BigDecimal::add),
                budget, settlement(tripId));
    }

    private List<Payment> settlement(Long tripId) {
        Map<Long, BigDecimal> balances = new LinkedHashMap<>();
        jdbc.sql("SELECT paid_by AS user_id, amount FROM trip_expenses WHERE trip_id = ? ORDER BY id")
                .param(tripId).query(Amount.class).list()
                .forEach(paid -> balances.merge(paid.userId(), paid.amount(), BigDecimal::add));
        jdbc.sql("""
                SELECT s.user_id, s.amount FROM expense_shares s JOIN trip_expenses e ON e.id = s.expense_id
                WHERE e.trip_id = ? ORDER BY s.expense_id, s.user_id
                """).param(tripId).query(Amount.class).list()
                .forEach(share -> balances.merge(share.userId(), share.amount().negate(), BigDecimal::add));
        List<Transfer> transfers = Split.settle(balances);
        if (transfers.isEmpty()) {
            return List.of();
        }
        Map<Long, String> names = new LinkedHashMap<>();
        jdbc.sql("""
                SELECT u.id, COALESCE(p.first_name, u.email) AS name FROM users u
                LEFT JOIN user_profiles p ON p.user_id = u.id WHERE u.id IN (:ids)
                """).param("ids", balances.keySet()).query(Name.class).list()
                .forEach(name -> names.put(name.id(), name.name()));
        return transfers.stream().map(transfer -> new Payment(names.get(transfer.from()),
                names.get(transfer.to()), transfer.amount())).toList();
    }

    /** Split between the given members, or everyone if the list is empty. */
    @Transactional
    public void add(String email, Long tripId, String title, BigDecimal amount, List<Long> sharedBy) {
        Long userId = access.requireMember(email, tripId);
        List<Long> everyone = memberIds(tripId);
        List<Long> people = sharedBy == null || sharedBy.isEmpty() ? everyone
                : sharedBy.stream().distinct().toList();
        if (!new HashSet<>(everyone).containsAll(people)) {
            throw new IllegalArgumentException("Costs can only be shared between members of the trip");
        }
        save(tripId, userId, title.trim(), amount, null, null, people);
    }

    /** You can remove what you added; the owner can remove anything except the bookings. */
    @Transactional
    public void delete(String email, Long tripId, Long expenseId) {
        Long userId = access.requireMember(email, tripId);
        Long paidBy = jdbc.sql("""
                SELECT paid_by FROM trip_expenses
                WHERE id = ? AND trip_id = ? AND checkout_id IS NULL AND own_booking_id IS NULL
                """).params(expenseId, tripId).query(Long.class).optional()
                .orElseThrow(() -> new TripNotFoundException("Expense not found"));
        if (!paidBy.equals(userId)) {
            access.requireOwner(email, tripId);
        }
        jdbc.sql("DELETE FROM trip_expenses WHERE id = ?").param(expenseId).update();
    }

    /** The bookings are paid by one person for the whole group, so they are a shared cost too. */
    @EventListener
    @Transactional
    public void checkoutFinished(CheckoutFinished checkout) {
        Long old = jdbc.sql("SELECT id FROM trip_expenses WHERE checkout_id = ?").param(checkout.checkoutId())
                .query(Long.class).optional().orElse(null);
        String title = checkout.confirmed() ? "Travel and hotel bookings" : "Charges for cancelling";
        if (checkout.cost().signum() <= 0) {
            jdbc.sql("DELETE FROM trip_expenses WHERE id = ?").param(old).update();
        } else if (old != null) {
            change(old, checkout.tripId(), title, checkout.cost());
        } else {
            save(checkout.tripId(), checkout.paidBy(), title, checkout.cost(), checkout.checkoutId(), null,
                    memberIds(checkout.tripId()));
        }
    }

    /** What did not come back stays a cost of those who shared the booking. Otherwise its cost goes away with it. */
    @EventListener
    @Transactional
    public void ownBookingCancelled(OwnBookingCancelled booking) {
        if (booking.lost().signum() > 0) {
            jdbc.sql("SELECT id FROM trip_expenses WHERE own_booking_id = ?").param(booking.bookingId())
                    .query(Long.class).optional().ifPresent(id -> {
                        jdbc.sql("UPDATE trip_expenses SET own_booking_id = NULL WHERE id = ?").param(id).update();
                        change(id, booking.tripId(), shortened("Cancelled: " + booking.title()), booking.lost());
                    });
        }
    }

    @EventListener
    @Transactional
    public void ownBookingChanged(OwnBookingChanged booking) {
        Long old = jdbc.sql("SELECT id FROM trip_expenses WHERE own_booking_id = ?").param(booking.bookingId())
                .query(Long.class).optional().orElse(null);
        if (booking.amount() == null) {
            jdbc.sql("DELETE FROM trip_expenses WHERE id = ?").param(old).update();
        } else if (old != null) {
            jdbc.sql("UPDATE trip_expenses SET paid_by = ? WHERE id = ?").params(booking.paidBy(), old).update();
            change(old, booking.tripId(), shortened(booking.title()), booking.amount());
        } else {
            save(booking.tripId(), booking.paidBy(), shortened(booking.title()), booking.amount(), null,
                    booking.bookingId(), memberIds(booking.tripId()));
        }
    }

    private static String shortened(String title) {
        return title.length() <= MAX_TITLE ? title : title.substring(0, MAX_TITLE);
    }

    private List<Long> memberIds(Long tripId) {
        return members.findAllByTripIdOrderByIdAsc(tripId).stream().map(TripMember::getUserId).toList();
    }

    private void save(Long tripId, Long paidBy, String title, BigDecimal amount, Long checkoutId,
            Long ownBookingId, List<Long> people) {
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        jdbc.sql("""
                INSERT INTO trip_expenses (trip_id, paid_by, title, amount, checkout_id, own_booking_id, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """).params(tripId, paidBy, title, amount, checkoutId, ownBookingId,
                        LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)).update(key);
        share(key.getKey().longValue(), amount, people);
    }

    /** A booking got another price. Whoever shared it still does, and nobody else. */
    private void change(Long expenseId, Long tripId, String title, BigDecimal amount) {
        List<Long> everyone = memberIds(tripId);
        List<Long> people = sharers(expenseId).stream().filter(everyone::contains).toList();
        jdbc.sql("UPDATE trip_expenses SET title = ?, amount = ? WHERE id = ?").params(title, amount, expenseId).update();
        share(expenseId, amount, people.isEmpty() ? everyone : people);
    }

    private List<Long> sharers(Long expenseId) {
        return jdbc.sql("SELECT user_id FROM expense_shares WHERE expense_id = ? ORDER BY user_id").param(expenseId)
                .query(Long.class).list();
    }

    private void share(Long expenseId, BigDecimal amount, List<Long> people) {
        jdbc.sql("DELETE FROM expense_shares WHERE expense_id = ?").param(expenseId).update();
        Split.equally(amount, people).forEach((person, share) ->
                jdbc.sql("INSERT INTO expense_shares (expense_id, user_id, amount) VALUES (?, ?, ?)")
                        .params(expenseId, person, share).update());
    }

    // ---------------- Somebody who joined later ----------------

    /**
     * Costs from before somebody joined.
     *
     * @param decided whether somebody has answered already
     */
    public record Newcomer(Long userId, String name, boolean decided, List<EarlierCost> costs) { }

    /**
     * @param shared    whether the newcomer pays a part of it
     * @param suggested whether everybody else shares it, so that the newcomer probably should too
     * @param people    how many people share it now
     */
    public record EarlierCost(Long id, String title, BigDecimal amount, String paidByName, boolean shared,
            boolean suggested, int people) { }

    private record NewcomerRow(Long userId, String name, boolean decided, Long until) { }

    /** Remembers which costs were there first. Only if there are any, somebody is asked about them. */
    boolean joined(Long tripId, Long userId) {
        return jdbc.sql("""
                UPDATE trip_members m SET m.earlier_costs_until =
                    (SELECT MAX(e.id) FROM trip_expenses e WHERE e.trip_id = m.trip_id)
                WHERE m.trip_id = ? AND m.user_id = ?
                    AND EXISTS (SELECT 1 FROM trip_expenses e WHERE e.trip_id = m.trip_id)""")
                .params(tripId, userId).update() > 0;
    }

    /** For those who may decide. Everybody else gets an empty list. */
    @Transactional(readOnly = true)
    public List<Newcomer> newcomers(String email, Long tripId) {
        Long me = access.requireMember(email, tripId);
        return rows(tripId).stream().filter(row -> mayDecide(me, tripId, row))
                .map(row -> new Newcomer(row.userId(), row.name(), row.decided(), earlierCosts(tripId, row)))
                .filter(newcomer -> !newcomer.costs().isEmpty()).toList();
    }

    /**
     * Shares exactly these earlier costs with somebody who joined later, and none of the others. So the same request
     * also takes it back.
     */
    @Transactional
    public void shareEarlier(String email, Long tripId, Long userId, List<Long> expenseIds) {
        Long me = access.requireMember(email, tripId);
        // One answer after the other, so that no share gets lost.
        jdbc.sql("SELECT id FROM trips WHERE id = ? FOR UPDATE").param(tripId).query(Long.class).single();
        NewcomerRow newcomer = rows(tripId).stream()
                .filter(row -> row.userId().equals(userId) && mayDecide(me, tripId, row)).findFirst()
                .orElseThrow(() -> new TripNotFoundException("Nothing to decide for this person"));
        List<EarlierCost> costs = earlierCosts(tripId, newcomer);
        if (!costs.stream().map(EarlierCost::id).toList().containsAll(expenseIds)) {
            throw new IllegalArgumentException("The costs have changed. Please look at them again.");
        }
        for (EarlierCost cost : costs) {
            List<Long> people = new ArrayList<>(sharers(cost.id()));
            boolean changes = expenseIds.contains(cost.id()) ? !people.contains(userId) && people.add(userId)
                    : people.size() > 1 && people.remove(userId);
            if (changes) {
                share(cost.id(), cost.amount(), people);
            }
        }
        jdbc.sql("UPDATE trip_members SET earlier_costs_decided = TRUE WHERE trip_id = ? AND user_id = ?")
                .params(tripId, userId).update();
    }

    private List<NewcomerRow> rows(Long tripId) {
        return jdbc.sql("""
                SELECT m.user_id, COALESCE(p.first_name, u.email) AS name, m.earlier_costs_decided AS decided,
                    m.earlier_costs_until AS until
                FROM trip_members m JOIN users u ON u.id = m.user_id LEFT JOIN user_profiles p ON p.user_id = u.id
                WHERE m.trip_id = ? AND m.earlier_costs_until IS NOT NULL ORDER BY m.id""")
                .param(tripId).query(NewcomerRow.class).list();
    }

    /** The owner, or whoever paid one of these costs. Nobody decides about their own part. */
    private boolean mayDecide(Long me, Long tripId, NewcomerRow newcomer) {
        return !me.equals(newcomer.userId()) && jdbc.sql("""
                SELECT EXISTS (SELECT 1 FROM trip_members WHERE trip_id = :trip AND user_id = :me AND role = 'OWNER')
                    OR EXISTS (SELECT 1 FROM trip_expenses WHERE trip_id = :trip AND paid_by = :me AND id <= :until)""")
                .param("trip", tripId).param("me", me).param("until", newcomer.until())
                .query(Boolean.class).single();
    }

    private List<EarlierCost> earlierCosts(Long tripId, NewcomerRow newcomer) {
        // "Everybody else" means those who were there before the newcomer.
        return jdbc.sql("""
                SELECT e.id, e.title, e.amount, COALESCE(p.first_name, u.email) AS paid_by_name,
                    EXISTS (SELECT 1 FROM expense_shares s WHERE s.expense_id = e.id AND s.user_id = :newcomer) AS shared,
                    NOT EXISTS (SELECT 1 FROM trip_members m WHERE m.trip_id = e.trip_id AND m.user_id <> :newcomer
                        AND COALESCE(m.earlier_costs_until, 0) < e.id AND NOT EXISTS
                        (SELECT 1 FROM expense_shares s WHERE s.expense_id = e.id AND s.user_id = m.user_id))
                        AS suggested,
                    (SELECT COUNT(*) FROM expense_shares s WHERE s.expense_id = e.id) AS people
                FROM trip_expenses e JOIN users u ON u.id = e.paid_by LEFT JOIN user_profiles p ON p.user_id = u.id
                WHERE e.trip_id = :trip AND e.id <= :until ORDER BY e.id""")
                .param("trip", tripId).param("newcomer", newcomer.userId()).param("until", newcomer.until())
                .query(EarlierCost.class).list();
    }
}
