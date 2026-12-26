-- Trips are shared: access is decided by membership, not by trips.user_id.
CREATE TABLE trip_members (
    id BIGINT NOT NULL AUTO_INCREMENT,
    trip_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    role VARCHAR(20) NOT NULL,
    preferences VARCHAR(500),
    personal_budget DECIMAL(12, 2),
    joined_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_trip_members PRIMARY KEY (id),
    CONSTRAINT uq_trip_members UNIQUE (trip_id, user_id),
    CONSTRAINT fk_trip_members_trip FOREIGN KEY (trip_id) REFERENCES trips(id) ON DELETE CASCADE,
    CONSTRAINT fk_trip_members_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX idx_trip_members_user ON trip_members(user_id);

INSERT INTO trip_members (trip_id, user_id, role)
SELECT id, user_id, 'OWNER' FROM trips;

-- The plan the user is looking at, and the trip it became once approved.
ALTER TABLE planning_sessions
    ADD COLUMN proposal JSON,
    ADD COLUMN trip_id BIGINT,
    ADD CONSTRAINT fk_planning_sessions_trip
        FOREIGN KEY (trip_id) REFERENCES trips(id) ON DELETE SET NULL;

-- A priced option from a travel provider that belongs to a trip.
CREATE TABLE travel_offers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    trip_id BIGINT NOT NULL,
    type VARCHAR(20) NOT NULL,
    provider VARCHAR(100) NOT NULL,
    provider_offer_id VARCHAR(100) NOT NULL,
    title VARCHAR(255) NOT NULL,
    price DECIMAL(12, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    details JSON NOT NULL,
    starts_at DATETIME,
    expires_at DATETIME NOT NULL,
    CONSTRAINT pk_travel_offers PRIMARY KEY (id),
    CONSTRAINT fk_travel_offers_trip FOREIGN KEY (trip_id) REFERENCES trips(id) ON DELETE CASCADE
);
CREATE INDEX idx_travel_offers_trip ON travel_offers(trip_id);

ALTER TABLE itinerary_items
    ADD COLUMN travel_offer_id BIGINT,
    ADD CONSTRAINT fk_itinerary_items_offer
        FOREIGN KEY (travel_offer_id) REFERENCES travel_offers(id) ON DELETE SET NULL;

CREATE TABLE ai_usage (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    session_id BIGINT,
    model VARCHAR(100) NOT NULL,
    input_tokens INT NOT NULL,
    output_tokens INT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_ai_usage PRIMARY KEY (id),
    CONSTRAINT fk_ai_usage_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX idx_ai_usage_user_day ON ai_usage(user_id, created_at);

CREATE TABLE ai_tool_calls (
    id BIGINT NOT NULL AUTO_INCREMENT,
    session_id BIGINT NOT NULL,
    tool VARCHAR(60) NOT NULL,
    arguments TEXT,
    succeeded BOOLEAN NOT NULL,
    duration_ms INT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_ai_tool_calls PRIMARY KEY (id),
    CONSTRAINT fk_ai_tool_calls_session
        FOREIGN KEY (session_id) REFERENCES planning_sessions(id) ON DELETE CASCADE
);
