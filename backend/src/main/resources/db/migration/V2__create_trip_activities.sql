
CREATE TABLE trip_activities (
    id BIGINT NOT NULL AUTO_INCREMENT,
    trip_id BIGINT NOT NULL,

    provider VARCHAR(50) NOT NULL,
    provider_place_id VARCHAR(255) NOT NULL,

    name VARCHAR(255) NOT NULL,
    formatted_address VARCHAR(500),

    city VARCHAR(150),
    state VARCHAR(150),
    country VARCHAR(100),

    latitude DECIMAL(10, 7),
    longitude DECIMAL(10, 7),

    categories JSON,

    source_name VARCHAR(150),
    attribution VARCHAR(500),
    license VARCHAR(255),

    sort_order INT NOT NULL DEFAULT 0,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_trip_activities PRIMARY KEY (id),

    CONSTRAINT fk_trip_activities_trip
        FOREIGN KEY (trip_id)
        REFERENCES trips(id)
        ON DELETE CASCADE,

    CONSTRAINT uq_trip_activity_provider_place
        UNIQUE (trip_id, provider, provider_place_id),

    CONSTRAINT chk_trip_activity_latitude
        CHECK (latitude IS NULL OR latitude BETWEEN -90 AND 90),

    CONSTRAINT chk_trip_activity_longitude
        CHECK (longitude IS NULL OR longitude BETWEEN -180 AND 180)
);

CREATE INDEX idx_trip_activities_trip_order
    ON trip_activities(trip_id, sort_order);
