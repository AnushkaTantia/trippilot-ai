-- People whom somebody often travels with. Numbers of ID cards are left out on purpose: the booking sites ask for them.
CREATE TABLE travellers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    birth_date DATE NOT NULL,
    gender VARCHAR(10) NOT NULL,
    berth VARCHAR(12),
    seat VARCHAR(10),
    meal VARCHAR(15),
    created_at DATETIME NOT NULL,

    CONSTRAINT pk_travellers PRIMARY KEY (id),
    CONSTRAINT fk_travellers_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- Who comes along. The others on the trip can see these people.
CREATE TABLE trip_travellers (
    trip_id BIGINT NOT NULL,
    traveller_id BIGINT NOT NULL,

    CONSTRAINT pk_trip_travellers PRIMARY KEY (trip_id, traveller_id),
    CONSTRAINT fk_trip_travellers_trip FOREIGN KEY (trip_id) REFERENCES trips(id) ON DELETE CASCADE,
    CONSTRAINT fk_trip_travellers_traveller FOREIGN KEY (traveller_id) REFERENCES travellers(id) ON DELETE CASCADE
);

-- A train ticket can be bought before there is a seat for it. Empty if nobody said.
ALTER TABLE own_bookings ADD COLUMN ticket_status VARCHAR(10);
