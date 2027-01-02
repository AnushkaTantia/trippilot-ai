package com.trippilot.admin;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trippilot.booking.Checkout;
import com.trippilot.booking.CheckoutRepository;
import com.trippilot.booking.CheckoutService;
import com.trippilot.common.exception.TripNotFoundException;
import com.trippilot.user.service.Admins;

/**
 * Finds people and payments for those who help them. It shows what is needed for that and no more: no tickets, no
 * travel companions, no conversations and no plans.
 */
@Service
class AdminSearch {

    private static final int SHORTEST = 3;
    private static final int MOST = 20;

    record FoundPerson(Long id, String name, String email, String status, LocalDateTime joinedAt) { }

    record FoundPayment(Long id, String tripTitle, String person, BigDecimal total, BigDecimal refunded, String status,
            LocalDateTime createdAt) { }

    record FoundMessage(String reference, String name, String topic, LocalDateTime createdAt, LocalDateTime closedAt) { }

    record Found(List<FoundPerson> people, List<FoundPayment> payments, List<FoundMessage> messages) { }

    record Account(Long id, String name, String email, String status, LocalDateTime joinedAt, int devices,
            LocalDateTime lastSeenAt) { }

    record TripRow(Long id, String title, LocalDate startDate, LocalDate endDate, String status, String role,
            int people, int ownBookings) { }

    record Action(String action, String admin, BigDecimal amount, String reason, LocalDateTime createdAt) { }

    record Person(Account account, boolean isAdmin, List<TripRow> trips, List<FoundPayment> payments,
            List<FoundMessage> messages, List<Action> history) { }

    record BookingRow(Long id, String type, String title, BigDecimal price, LocalDateTime startsAt, String status,
            String reference, BigDecimal charge) { }

    record PaymentDetails(Long personId, String gateway, String orderId, String paymentId, String refundId,
            BigDecimal goodwill, String failureReason, int attempts, LocalDateTime nextRunAt) { }

    /** @param canPayBack what is left of the payment */
    record Payment(FoundPayment payment, PaymentDetails details, BigDecimal canPayBack, boolean canCancel,
            List<BookingRow> bookings, List<Action> history) { }

    private static final String PERSON_NAME = "TRIM(CONCAT_WS(' ', p.first_name, p.last_name))";
    private static final String PAYMENTS = """
            SELECT c.id, c.trip_title, u.email AS person, c.total, c.refunded_amount AS refunded, c.status, c.created_at
            FROM checkouts c JOIN users u ON u.id = c.user_id WHERE\s""";
    private static final String MESSAGES = """
            SELECT reference, name, topic, created_at, closed_at FROM contact_messages WHERE\s""";

    private final JdbcClient jdbc;
    private final Admins admins;
    private final CheckoutRepository checkouts;
    private final CheckoutService bookings;

    AdminSearch(JdbcClient jdbc, Admins admins, CheckoutRepository checkouts, CheckoutService bookings) {
        this.jdbc = jdbc;
        this.admins = admins;
        this.checkouts = checkouts;
        this.bookings = bookings;
    }

    /** By name, email address, booking number, or the number of a payment or message. */
    @Transactional(readOnly = true)
    public Found find(String words) {
        String text = words.trim();
        if (text.length() < SHORTEST) {
            throw new IllegalArgumentException("Please type at least " + SHORTEST + " letters or numbers.");
        }
        // "%" and "_" mean themselves here.
        String part = "%" + text.replaceAll("([!%_])", "!$1") + "%";
        List<FoundPerson> people = jdbc.sql("""
                SELECT u.id, %s AS name, u.email, u.status, u.created_at AS joined_at
                FROM users u LEFT JOIN user_profiles p ON p.user_id = u.id
                WHERE u.status <> 'DELETED' AND (u.email LIKE :part ESCAPE '!' OR %s LIKE :part ESCAPE '!'
                    OR u.id IN (SELECT booked_by FROM own_bookings WHERE reference = :text))
                ORDER BY u.email = :text DESC, u.id DESC LIMIT :most""".formatted(PERSON_NAME, PERSON_NAME))
                .param("part", part).param("text", text).param("most", MOST).query(FoundPerson.class).list();
        List<FoundPayment> payments = jdbc.sql(PAYMENTS + """
                c.payment_id = :text OR c.order_id = :text OR c.refund_id = :text OR u.email = :text
                    OR c.id IN (SELECT checkout_id FROM bookings WHERE provider_reference = :text)
                ORDER BY c.id DESC LIMIT :most""")
                .param("text", text).param("most", MOST).query(FoundPayment.class).list();
        List<FoundMessage> messages = jdbc.sql(MESSAGES + """
                reference = :reference OR email = :text ORDER BY id DESC LIMIT :most""")
                .param("reference", text.toUpperCase(Locale.ROOT)).param("text", text).param("most", MOST)
                .query(FoundMessage.class).list();
        return new Found(people, payments, messages);
    }

    @Transactional(readOnly = true)
    public Person person(Long id) {
        Account account = jdbc.sql("""
                SELECT u.id, %s AS name, u.email, u.status, u.created_at AS joined_at,
                    (SELECT COUNT(*) FROM login_sessions s WHERE s.user_id = u.id) AS devices,
                    (SELECT MAX(s.renewed_at) FROM login_sessions s WHERE s.user_id = u.id) AS last_seen_at
                FROM users u LEFT JOIN user_profiles p ON p.user_id = u.id WHERE u.id = ?""".formatted(PERSON_NAME))
                .param(id).query(Account.class).optional()
                .orElseThrow(() -> new TripNotFoundException("There is no such account"));
        List<TripRow> trips = jdbc.sql("""
                SELECT t.id, t.title, t.start_date, t.end_date, t.status, m.role,
                    (SELECT COUNT(*) FROM trip_members x WHERE x.trip_id = t.id) AS people,
                    (SELECT COUNT(*) FROM own_bookings b WHERE b.trip_id = t.id) AS own_bookings
                FROM trips t JOIN trip_members m ON m.trip_id = t.id WHERE m.user_id = ?
                ORDER BY t.start_date DESC, t.id DESC LIMIT 50""").param(id).query(TripRow.class).list();
        return new Person(account, admins.isAdmin(account.email()), trips,
                jdbc.sql(PAYMENTS + "c.user_id = ? ORDER BY c.id DESC LIMIT 50").param(id)
                        .query(FoundPayment.class).list(),
                jdbc.sql(MESSAGES + "user_id = ? ORDER BY id DESC LIMIT 50").param(id)
                        .query(FoundMessage.class).list(),
                history("a.user_id = ?", id));
    }

    @Transactional(readOnly = true)
    public Payment payment(Long id) {
        FoundPayment payment = jdbc.sql(PAYMENTS + "c.id = ?").param(id).query(FoundPayment.class).optional()
                .orElseThrow(() -> new TripNotFoundException("There is no such payment"));
        PaymentDetails details = jdbc.sql("""
                SELECT user_id AS person_id, payment_gateway AS gateway, order_id, payment_id, refund_id, goodwill,
                    failure_reason, attempts, next_run_at FROM checkouts WHERE id = ?""")
                .param(id).query(PaymentDetails.class).single();
        Checkout checkout = checkouts.findById(id).orElseThrow();
        return new Payment(payment, details, bookings.canPayBack(checkout), "CONFIRMED".equals(payment.status()),
                jdbc.sql("""
                        SELECT id, type, title, price, starts_at, status, provider_reference AS reference,
                            cancellation_charge AS charge
                        FROM bookings WHERE checkout_id = ? ORDER BY starts_at, id""")
                        .param(id).query(BookingRow.class).list(),
                history("a.checkout_id = ?", id));
    }

    private List<Action> history(String condition, Long id) {
        return jdbc.sql("""
                SELECT a.action, u.email AS admin, a.amount, a.reason, a.created_at
                FROM admin_actions a LEFT JOIN users u ON u.id = a.admin_id
                WHERE %s ORDER BY a.id DESC LIMIT 50""".formatted(condition)).param(id).query(Action.class).list();
    }
}
