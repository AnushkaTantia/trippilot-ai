-- Times are in UTC. Codes, links and logins are stored as hashes, so this table alone opens nothing.

-- Somebody wants an account. It is created once they type the code from the email.
CREATE TABLE registrations (
    id CHAR(36) NOT NULL,
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100),
    code_hash VARCHAR(255) NOT NULL,
    attempts INT NOT NULL DEFAULT 0,
    expires_at DATETIME NOT NULL,

    CONSTRAINT pk_registrations PRIMARY KEY (id)
);

CREATE INDEX idx_registrations_email ON registrations(email);

-- Links for a new password
CREATE TABLE password_resets (
    token_hash CHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    expires_at DATETIME NOT NULL,

    CONSTRAINT pk_password_resets PRIMARY KEY (token_hash),
    CONSTRAINT fk_password_resets_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- One row for each browser in which somebody is signed in
CREATE TABLE login_sessions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    token_hash CHAR(64) NOT NULL,
    -- The token before the last renewal, to recognise a copy that somebody else uses
    previous_hash CHAR(64),
    renewed_at DATETIME NOT NULL,
    -- FALSE ends the login with the browser
    remember BOOLEAN NOT NULL,
    device VARCHAR(60) NOT NULL,
    expires_at DATETIME NOT NULL,

    CONSTRAINT pk_login_sessions PRIMARY KEY (id),
    CONSTRAINT uq_login_sessions_token UNIQUE (token_hash),
    CONSTRAINT fk_login_sessions_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX idx_login_sessions_previous ON login_sessions(previous_hash);
