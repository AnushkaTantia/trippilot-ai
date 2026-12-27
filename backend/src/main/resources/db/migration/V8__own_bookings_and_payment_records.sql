-- What travellers have booked themselves on other websites.
CREATE TABLE own_bookings (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    trip_id BIGINT NOT NULL,
    -- Copied from the plan, so that a booking stays when the plan changes.
    type VARCHAR(20) NOT NULL,
    title VARCHAR(255) NOT NULL,
    starts_at DATETIME NOT NULL,
    reference VARCHAR(50),
    amount DECIMAL(12, 2),
    booked_by BIGINT NOT NULL,
    created_at DATETIME NOT NULL,
    CONSTRAINT uq_own_bookings UNIQUE (trip_id, type, starts_at, title),
    CONSTRAINT fk_own_bookings_trip FOREIGN KEY (trip_id) REFERENCES trips(id) ON DELETE CASCADE,
    CONSTRAINT fk_own_bookings_user FOREIGN KEY (booked_by) REFERENCES users(id) ON DELETE CASCADE
);

ALTER TABLE trip_expenses
    ADD COLUMN own_booking_id BIGINT UNIQUE,
    ADD CONSTRAINT fk_trip_expenses_own_booking
        FOREIGN KEY (own_booking_id) REFERENCES own_bookings(id) ON DELETE CASCADE;

-- Payments and refunds must stay on record when their trip is deleted.
ALTER TABLE checkouts
    DROP FOREIGN KEY fk_checkouts_trip,
    MODIFY trip_id BIGINT NULL,
    ADD COLUMN trip_title VARCHAR(200);
UPDATE checkouts c JOIN trips t ON t.id = c.trip_id SET c.trip_title = t.title;
ALTER TABLE checkouts
    MODIFY trip_title VARCHAR(200) NOT NULL,
    ADD CONSTRAINT fk_checkouts_trip FOREIGN KEY (trip_id) REFERENCES trips(id) ON DELETE SET NULL;
