-- One checkout pays for and books everything in a trip.
CREATE TABLE checkouts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    trip_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    total DECIMAL(12, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    payment_gateway VARCHAR(20) NOT NULL,
    order_id VARCHAR(100),
    payment_id VARCHAR(100),
    refund_id VARCHAR(100),
    failure_reason VARCHAR(255),
    attempts INT NOT NULL DEFAULT 0,
    next_run_at DATETIME(3),
    expires_at DATETIME NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_checkouts PRIMARY KEY (id),
    CONSTRAINT uq_checkouts_key UNIQUE (user_id, idempotency_key),
    CONSTRAINT uq_checkouts_order UNIQUE (order_id),
    CONSTRAINT fk_checkouts_trip FOREIGN KEY (trip_id) REFERENCES trips(id) ON DELETE CASCADE,
    CONSTRAINT fk_checkouts_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX idx_checkouts_due ON checkouts(next_run_at);

CREATE TABLE bookings (
    id BIGINT NOT NULL AUTO_INCREMENT,
    checkout_id BIGINT NOT NULL,
    travel_offer_id BIGINT,
    provider_offer_id VARCHAR(100) NOT NULL,
    type VARCHAR(20) NOT NULL,
    title VARCHAR(255) NOT NULL,
    price DECIMAL(12, 2) NOT NULL,
    starts_at DATETIME,
    status VARCHAR(20) NOT NULL,
    provider_reference VARCHAR(50),
    CONSTRAINT pk_bookings PRIMARY KEY (id),
    CONSTRAINT uq_bookings_reference UNIQUE (provider_reference),
    CONSTRAINT fk_bookings_checkout FOREIGN KEY (checkout_id) REFERENCES checkouts(id) ON DELETE CASCADE,
    CONSTRAINT fk_bookings_offer FOREIGN KEY (travel_offer_id) REFERENCES travel_offers(id) ON DELETE SET NULL
);

-- Events are saved with the change they describe and sent to Kafka afterwards.
CREATE TABLE outbox_events (
    id BIGINT NOT NULL AUTO_INCREMENT,
    event_id VARCHAR(36) NOT NULL,
    topic VARCHAR(60) NOT NULL,
    event_key VARCHAR(60) NOT NULL,
    payload JSON NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at TIMESTAMP NULL,
    CONSTRAINT pk_outbox_events PRIMARY KEY (id)
);
CREATE INDEX idx_outbox_unpublished ON outbox_events(published_at, id);
