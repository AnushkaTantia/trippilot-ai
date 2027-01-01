-- What it cost to cancel. The rest of the price was paid back.
ALTER TABLE bookings ADD COLUMN cancellation_charge DECIMAL(12, 2);

ALTER TABLE checkouts ADD COLUMN refunded_amount DECIMAL(12, 2) NOT NULL DEFAULT 0;
UPDATE checkouts SET refunded_amount = total WHERE refund_id IS NOT NULL;

-- Tickets and vouchers, as people got them from the booking websites.
CREATE TABLE trip_files (
    id BIGINT NOT NULL AUTO_INCREMENT,
    trip_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    -- Empty for papers that belong to the whole trip, and when the booking is taken off the list.
    own_booking_id BIGINT,
    name VARCHAR(100) NOT NULL,
    content_type VARCHAR(30) NOT NULL,
    size INT NOT NULL,
    content MEDIUMBLOB NOT NULL,
    created_at DATETIME NOT NULL,

    CONSTRAINT pk_trip_files PRIMARY KEY (id),
    CONSTRAINT fk_trip_files_trip FOREIGN KEY (trip_id) REFERENCES trips(id) ON DELETE CASCADE,
    CONSTRAINT fk_trip_files_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_trip_files_booking FOREIGN KEY (own_booking_id) REFERENCES own_bookings(id) ON DELETE SET NULL
);
