
-- ============================================================
-- V4: Planning sessions and agent workflow persistence
-- ============================================================

-- 1. Planning sessions
CREATE TABLE planning_sessions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,

    status VARCHAR(40) NOT NULL DEFAULT 'COLLECTING_INFORMATION',

    initial_message TEXT NOT NULL,
    requirements JSON,
    missing_information JSON,

    destination_preference VARCHAR(40) NOT NULL DEFAULT 'OPEN_TO_SUGGESTIONS',

    confirmed_at TIMESTAMP NULL,
    completed_at TIMESTAMP NULL,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_planning_sessions PRIMARY KEY (id),

    CONSTRAINT fk_planning_sessions_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE
);

CREATE INDEX idx_planning_sessions_user_status
    ON planning_sessions(user_id, status);

CREATE INDEX idx_planning_sessions_user_updated
    ON planning_sessions(user_id, updated_at);


-- 2. Planning conversation messages
CREATE TABLE planning_messages (
    id BIGINT NOT NULL AUTO_INCREMENT,
    session_id BIGINT NOT NULL,

    sequence_number INT NOT NULL,
    role VARCHAR(30) NOT NULL,
    content TEXT NOT NULL,

    metadata JSON,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_planning_messages PRIMARY KEY (id),

    CONSTRAINT fk_planning_messages_session
        FOREIGN KEY (session_id)
        REFERENCES planning_sessions(id)
        ON DELETE CASCADE,

    CONSTRAINT uq_planning_message_sequence
        UNIQUE (session_id, sequence_number),

    CONSTRAINT chk_planning_message_sequence
        CHECK (sequence_number >= 1)
);

CREATE INDEX idx_planning_messages_session_created
    ON planning_messages(session_id, created_at);


-- 3. Agent planning tasks
CREATE TABLE planning_tasks (
    id BIGINT NOT NULL AUTO_INCREMENT,
    session_id BIGINT NOT NULL,

    task_type VARCHAR(50) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',

    input_data JSON,
    output_data JSON,

    attempt_count INT NOT NULL DEFAULT 0,
    error_code VARCHAR(100),
    error_message TEXT,

    started_at TIMESTAMP NULL,
    completed_at TIMESTAMP NULL,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_planning_tasks PRIMARY KEY (id),

    CONSTRAINT fk_planning_tasks_session
        FOREIGN KEY (session_id)
        REFERENCES planning_sessions(id)
        ON DELETE CASCADE,

    CONSTRAINT chk_planning_task_attempts
        CHECK (attempt_count >= 0)
);

CREATE INDEX idx_planning_tasks_session_status
    ON planning_tasks(session_id, status);

CREATE INDEX idx_planning_tasks_type_status
    ON planning_tasks(task_type, status);


-- 4. Destination and other planning recommendations
CREATE TABLE planning_recommendations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    session_id BIGINT NOT NULL,
    task_id BIGINT,

    recommendation_type VARCHAR(40) NOT NULL,
    name VARCHAR(255) NOT NULL,
    country VARCHAR(100),

    summary TEXT,
    estimated_budget DECIMAL(12, 2),
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',

    score DECIMAL(6, 3),
    source_data JSON,

    status VARCHAR(30) NOT NULL DEFAULT 'SUGGESTED',
    sort_order INT NOT NULL DEFAULT 0,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_planning_recommendations PRIMARY KEY (id),

    CONSTRAINT fk_planning_recommendations_session
        FOREIGN KEY (session_id)
        REFERENCES planning_sessions(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_planning_recommendations_task
        FOREIGN KEY (task_id)
        REFERENCES planning_tasks(id)
        ON DELETE SET NULL,

    CONSTRAINT chk_planning_recommendation_budget
        CHECK (estimated_budget IS NULL OR estimated_budget >= 0)
);

CREATE INDEX idx_planning_recommendations_session
    ON planning_recommendations(session_id, sort_order);

CREATE INDEX idx_planning_recommendations_task
    ON planning_recommendations(task_id);
