package com.trippilot.group;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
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
        jdbc.sql("DELETE FROM trip_expenses WHERE checkout_id = ?").param(checkout.checkoutId()).update();
        if (checkout.cost().signum() > 0) {
            save(checkout.tripId(), checkout.paidBy(), checkout.confirmed() ? "Travel and hotel bookings"
                    : "Charges for cancelling", checkout.cost(), checkout.checkoutId(), null,
                    memberIds(checkout.tripId()));
        }
    }

    /** What did not come back stays a cost of the group. */
    @EventListener
    @Transactional
    public void ownBookingCancelled(OwnBookingCancelled booking) {
        if (booking.lost().signum() > 0) {
            save(booking.tripId(), booking.paidBy(), shortened("Cancelled: " + booking.title()), booking.lost(), null,
                    null, memberIds(booking.tripId()));
        }
    }

    @EventListener
    @Transactional
    public void ownBookingChanged(OwnBookingChanged booking) {
        jdbc.sql("DELETE FROM trip_expenses WHERE own_booking_id = ?").param(booking.bookingId()).update();
        if (booking.amount() != null) {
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
        Split.equally(amount, people).forEach((person, share) ->
                jdbc.sql("INSERT INTO expense_shares (expense_id, user_id, amount) VALUES (?, ?, ?)")
                        .params(key.getKey(), person, share).update());
    }
}
