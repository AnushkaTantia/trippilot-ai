-- Plans of visitors without an account. Whoever knows the ID can open the plan, so it is a random UUID.
CREATE TABLE guest_plans (
    id CHAR(36) NOT NULL,
    title VARCHAR(400) NOT NULL,
    plan JSON NOT NULL,
    -- In UTC. The plan is deleted afterwards.
    expires_at DATETIME NOT NULL,
    -- Set when somebody has taken the plan into an account.
    session_id BIGINT NULL,

    CONSTRAINT pk_guest_plans PRIMARY KEY (id),
    CONSTRAINT fk_guest_plans_session
        FOREIGN KEY (session_id) REFERENCES planning_sessions(id) ON DELETE CASCADE
);

CREATE INDEX idx_guest_plans_expires ON guest_plans(expires_at);
