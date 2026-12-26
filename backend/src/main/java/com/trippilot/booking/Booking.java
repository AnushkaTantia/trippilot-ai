package com.trippilot.booking;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.trippilot.travel.OfferType;
import com.trippilot.travel.TravelOffer;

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
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One thing to book with a provider. */
@Entity
@Table(name = "bookings")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Booking {

    public enum Status { PENDING, BOOKED, FAILED, CANCELLED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "checkout_id", nullable = false)
    private Long checkoutId;

    @Column(name = "travel_offer_id")
    private Long travelOfferId;

    @Column(name = "provider_offer_id", nullable = false, length = 100)
    private String providerOfferId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "varchar(20)")
    private OfferType type;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private BigDecimal price;

    @Column(name = "starts_at")
    private LocalDateTime startsAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "varchar(20)")
    private Status status = Status.PENDING;

    @Column(name = "provider_reference", length = 50)
    private String providerReference;

    Booking(Long checkoutId, TravelOffer offer) {
        this.checkoutId = checkoutId;
        this.travelOfferId = offer.getId();
        this.providerOfferId = offer.getProviderOfferId();
        this.type = offer.getType();
        this.title = offer.getTitle();
        this.price = offer.getPrice();
        this.startsAt = offer.getStartsAt();
    }

    /** Identifies this booking to the provider, however often we have to ask. */
    String idempotencyKey() {
        return "trippilot-booking-" + id;
    }
}
