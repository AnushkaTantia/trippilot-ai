CREATE TABLE trip_invitations (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    trip_id BIGINT NOT NULL,
    -- Only a hash is stored, so a leaked database does not leak working links.
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    role VARCHAR(20) NOT NULL,
    expires_at DATETIME NOT NULL,
    CONSTRAINT fk_trip_invitations_trip FOREIGN KEY (trip_id) REFERENCES trips(id) ON DELETE CASCADE
);

CREATE TABLE trip_comments (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    trip_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    text VARCHAR(1000) NOT NULL,
    created_at DATETIME NOT NULL,
    CONSTRAINT fk_trip_comments_trip FOREIGN KEY (trip_id) REFERENCES trips(id) ON DELETE CASCADE,
    CONSTRAINT fk_trip_comments_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE item_votes (
    itinerary_item_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    value TINYINT NOT NULL,
    PRIMARY KEY (itinerary_item_id, user_id),
    CONSTRAINT fk_item_votes_item FOREIGN KEY (itinerary_item_id) REFERENCES itinerary_items(id) ON DELETE CASCADE,
    CONSTRAINT fk_item_votes_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE trip_expenses (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    trip_id BIGINT NOT NULL,
    paid_by BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    amount DECIMAL(12, 2) NOT NULL,
    -- Set for the expense that TripPilot adds when bookings are paid.
    checkout_id BIGINT UNIQUE,
    created_at DATETIME NOT NULL,
    CONSTRAINT fk_trip_expenses_trip FOREIGN KEY (trip_id) REFERENCES trips(id) ON DELETE CASCADE,
    CONSTRAINT fk_trip_expenses_user FOREIGN KEY (paid_by) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_trip_expenses_checkout FOREIGN KEY (checkout_id) REFERENCES checkouts(id) ON DELETE CASCADE
);

CREATE TABLE expense_shares (
    expense_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    amount DECIMAL(12, 2) NOT NULL,
    PRIMARY KEY (expense_id, user_id),
    CONSTRAINT fk_expense_shares_expense FOREIGN KEY (expense_id) REFERENCES trip_expenses(id) ON DELETE CASCADE,
    CONSTRAINT fk_expense_shares_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- A problem during the trip and the change TripPilot suggests. Nothing changes until it is approved.
CREATE TABLE trip_disruptions (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    trip_id BIGINT NOT NULL,
    booking_id BIGINT NOT NULL,
    event_id VARCHAR(64) NOT NULL UNIQUE,
    status VARCHAR(20) NOT NULL,
    summary VARCHAR(500) NOT NULL,
    changes JSON NOT NULL,
    created_at DATETIME NOT NULL,
    CONSTRAINT fk_trip_disruptions_trip FOREIGN KEY (trip_id) REFERENCES trips(id) ON DELETE CASCADE,
    CONSTRAINT fk_trip_disruptions_booking FOREIGN KEY (booking_id) REFERENCES bookings(id) ON DELETE CASCADE
);

-- Set when a conversation changes an existing trip instead of planning a new one.
ALTER TABLE planning_sessions
    ADD COLUMN changes_trip_id BIGINT,
    ADD CONSTRAINT fk_planning_sessions_changes_trip
        FOREIGN KEY (changes_trip_id) REFERENCES trips(id) ON DELETE CASCADE;
