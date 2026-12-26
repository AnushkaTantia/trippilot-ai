CREATE TABLE sim_offers (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    type VARCHAR(20) NOT NULL,
    provider VARCHAR(100) NOT NULL,
    title VARCHAR(255) NOT NULL,
    price DECIMAL(12, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    details TEXT NOT NULL,
    expires_at DATETIME NOT NULL
);

CREATE INDEX idx_sim_offers_expires ON sim_offers(expires_at);

CREATE TABLE sim_bookings (
    reference VARCHAR(20) NOT NULL PRIMARY KEY,
    idempotency_key VARCHAR(100) NOT NULL,
    offer_id VARCHAR(36) NOT NULL,
    type VARCHAR(20) NOT NULL,
    title VARCHAR(255) NOT NULL,
    amount DECIMAL(12, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    status VARCHAR(20) NOT NULL,
    moved_to DATETIME,
    created_at DATETIME NOT NULL,
    CONSTRAINT uq_sim_bookings_key UNIQUE (idempotency_key)
);

CREATE TABLE sim_scenarios (
    name VARCHAR(40) NOT NULL PRIMARY KEY,
    description VARCHAR(255) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT FALSE
);

INSERT INTO sim_scenarios (name, description) VALUES
    ('FLIGHT_SOLD_OUT', 'Every flight booking fails as sold out'),
    ('TRAIN_SOLD_OUT', 'Every train booking fails as sold out'),
    ('HOTEL_SOLD_OUT', 'Every hotel booking fails as sold out'),
    ('CAB_SOLD_OUT', 'No cabs can be booked'),
    ('RESTAURANT_SOLD_OUT', 'No restaurant tables can be booked'),
    ('PROVIDER_DOWN', 'All provider calls return 503'),
    ('SLOW_RESPONSES', 'All provider calls take 8 seconds');
