package com.trippilot.booking;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

/** One payment that books everything in a trip. Times are in UTC. */
@Entity
@Table(name = "checkouts")
@Getter
@Setter
public class Checkout {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Null once the trip is deleted. The payment stays on record. */
    @Column(name = "trip_id")
    private Long tripId;

    @Column(name = "trip_title", nullable = false, length = 200)
    private String tripTitle;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "varchar(20)")
    @Setter(AccessLevel.NONE)
    private CheckoutStatus status = CheckoutStatus.PENDING_PAYMENT;

    @Column(nullable = false)
    private BigDecimal total;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "idempotency_key", nullable = false, length = 100)
    private String idempotencyKey;

    @Column(name = "payment_gateway", nullable = false, length = 20)
    private String paymentGateway;

    @Column(name = "order_id", length = 100)
    private String orderId;

    @Column(name = "payment_id", length = 100)
    private String paymentId;

    @Column(name = "refund_id", length = 100)
    private String refundId;

    /** All refunds together. */
    @Column(name = "refunded_amount", nullable = false)
    private BigDecimal refundedAmount = BigDecimal.ZERO;

    /** Paid back on top of what the rules allow, because somebody at TripPilot decided so. */
    @Column(nullable = false)
    private BigDecimal goodwill = BigDecimal.ZERO;

    @Column(name = "failure_reason")
    private String failureReason;

    /** Failed tries of the current step. */
    @Column(nullable = false)
    private int attempts;

    /** When the booking process should next work on this checkout, or null if it has nothing to do. */
    @Column(name = "next_run_at")
    private LocalDateTime nextRunAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    void moveTo(CheckoutStatus next) {
        if (!status.canMoveTo(next)) {
            throw new IllegalStateException("Checkout " + id + " cannot go from " + status + " to " + next);
        }
        status = next;
        attempts = 0;
    }
}
