
CREATE TABLE itineraries (
    id BIGINT NOT NULL AUTO_INCREMENT,
    trip_id BIGINT NOT NULL,
    version INT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    title VARCHAR(200) NOT NULL,
    summary TEXT,
    generation_source VARCHAR(30) NOT NULL,
    model_name VARCHAR(100),
    total_estimated_cost DECIMAL(12, 2),
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    generation_metadata JSON,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_itineraries PRIMARY KEY (id),
    CONSTRAINT fk_itineraries_trip
        FOREIGN KEY (trip_id) REFERENCES trips(id)
        ON DELETE CASCADE,
    CONSTRAINT uq_itinerary_trip_version
        UNIQUE (trip_id, version),
    CONSTRAINT chk_itinerary_version CHECK (version >= 1),
    CONSTRAINT chk_itinerary_cost
        CHECK (total_estimated_cost IS NULL OR total_estimated_cost >= 0)
);

CREATE INDEX idx_itineraries_trip_status
    ON itineraries(trip_id, status);


CREATE TABLE itinerary_days (
    id BIGINT NOT NULL AUTO_INCREMENT,
    itinerary_id BIGINT NOT NULL,
    day_number INT NOT NULL,
    itinerary_date DATE,
    title VARCHAR(200),
    description TEXT,
    estimated_cost DECIMAL(12, 2),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_itinerary_days PRIMARY KEY (id),
    CONSTRAINT fk_itinerary_days_itinerary
        FOREIGN KEY (itinerary_id) REFERENCES itineraries(id)
        ON DELETE CASCADE,
    CONSTRAINT uq_itinerary_day_number
        UNIQUE (itinerary_id, day_number),
    CONSTRAINT chk_itinerary_day_number CHECK (day_number >= 1),
    CONSTRAINT chk_itinerary_day_cost
        CHECK (estimated_cost IS NULL OR estimated_cost >= 0)
);

CREATE INDEX idx_itinerary_days_itinerary
    ON itinerary_days(itinerary_id, day_number);


CREATE TABLE itinerary_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    day_id BIGINT NOT NULL,
    trip_activity_id BIGINT,
    item_type VARCHAR(30) NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    start_time TIME,
    end_time TIME,
    location_name VARCHAR(255),
    formatted_address VARCHAR(500),
    latitude DECIMAL(10, 7),
    longitude DECIMAL(10, 7),
    estimated_cost DECIMAL(12, 2),
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    cost_source VARCHAR(30) NOT NULL DEFAULT 'ESTIMATE',
    sort_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_itinerary_items PRIMARY KEY (id),
    CONSTRAINT fk_itinerary_items_day
        FOREIGN KEY (day_id) REFERENCES itinerary_days(id)
        ON DELETE CASCADE,
    CONSTRAINT fk_itinerary_items_trip_activity
        FOREIGN KEY (trip_activity_id) REFERENCES trip_activities(id)
        ON DELETE SET NULL,
    CONSTRAINT chk_itinerary_item_cost
        CHECK (estimated_cost IS NULL OR estimated_cost >= 0),
    CONSTRAINT chk_itinerary_item_latitude
        CHECK (latitude IS NULL OR latitude BETWEEN -90 AND 90),
    CONSTRAINT chk_itinerary_item_longitude
        CHECK (longitude IS NULL OR longitude BETWEEN -180 AND 180),
    CONSTRAINT chk_itinerary_item_time
        CHECK (
            start_time IS NULL
            OR end_time IS NULL
            OR end_time >= start_time
        )
);

CREATE INDEX idx_itinerary_items_day_order
    ON itinerary_items(day_id, sort_order);

CREATE INDEX idx_itinerary_items_trip_activity
    ON itinerary_items(trip_activity_id);
