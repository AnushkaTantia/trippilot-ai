package com.trippilot.travel;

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
import lombok.Getter;
import lombok.Setter;

/** An offer that belongs to a trip and can be booked. */
@Entity
@Table(name = "travel_offers")
@Getter
@Setter
public class TravelOffer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "trip_id", nullable = false)
    private Long tripId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "varchar(20)")
    private OfferType type;

    @Column(nullable = false, length = 100)
    private String provider;

    @Column(name = "provider_offer_id", nullable = false, length = 100)
    private String providerOfferId;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private BigDecimal price;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, columnDefinition = "json")
    private String details;

    @Column(name = "starts_at")
    private LocalDateTime startsAt;

    /** In UTC. */
    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;
}
