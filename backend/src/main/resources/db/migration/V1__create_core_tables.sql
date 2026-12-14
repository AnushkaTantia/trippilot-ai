-- ============================================================
-- V1: Core TripPilot database schema
-- ============================================================

-- ----------------------------
-- 1. Users
-- ----------------------------
CREATE TABLE users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(30) NOT NULL DEFAULT 'USER',
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uq_users_email UNIQUE (email)
);


-- ----------------------------
-- 2. User profiles
-- ----------------------------
CREATE TABLE user_profiles (
    user_id BIGINT NOT NULL,
    first_name VARCHAR(100),
    last_name VARCHAR(100),
    phone VARCHAR(30),
    profile_image_url VARCHAR(500),
    bio VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_user_profiles PRIMARY KEY (user_id),

    CONSTRAINT fk_user_profiles_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE
);


-- ----------------------------
-- 3. User travel preferences
-- ----------------------------
CREATE TABLE user_preferences (
    user_id BIGINT NOT NULL,
    travel_style VARCHAR(50),
    preferred_transport VARCHAR(50),
    preferred_accommodation VARCHAR(50),
    preferred_budget_level VARCHAR(30),
    dietary_preferences JSON,
    accessibility_preferences JSON,
    other_preferences JSON,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_user_preferences PRIMARY KEY (user_id),

    CONSTRAINT fk_user_preferences_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE
);


-- ----------------------------
-- 4. Trips
-- ----------------------------
CREATE TABLE trips (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    destination VARCHAR(255),
    destination_country VARCHAR(100),
    origin VARCHAR(255),
    start_date DATE,
    end_date DATE,
    traveler_count INT NOT NULL DEFAULT 1,
    estimated_budget DECIMAL(12, 2),
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    travel_style VARCHAR(50),
    status VARCHAR(30) NOT NULL DEFAULT 'PLANNING',
    planning_requirements JSON,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_trips PRIMARY KEY (id),

    CONSTRAINT fk_trips_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE,

    CONSTRAINT chk_trips_traveler_count
        CHECK (traveler_count >= 1),

    CONSTRAINT chk_trips_budget
        CHECK (estimated_budget IS NULL OR estimated_budget >= 0),

    CONSTRAINT chk_trips_dates
        CHECK (
            start_date IS NULL
            OR end_date IS NULL
            OR end_date >= start_date
        )
);


-- ----------------------------
-- 5. Indexes
-- ----------------------------
CREATE INDEX idx_trips_user_id
    ON trips(user_id);

CREATE INDEX idx_trips_user_status
    ON trips(user_id, status);

CREATE INDEX idx_trips_start_date
    ON trips(start_date);