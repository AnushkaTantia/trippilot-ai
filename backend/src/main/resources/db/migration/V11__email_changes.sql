-- Somebody wants to use another email address. It changes once they type the code that was sent there.
CREATE TABLE email_changes (
    user_id BIGINT NOT NULL,
    email VARCHAR(255) NOT NULL,
    code_hash VARCHAR(255) NOT NULL,
    attempts INT NOT NULL DEFAULT 0,
    -- In UTC
    expires_at DATETIME NOT NULL,

    CONSTRAINT pk_email_changes PRIMARY KEY (user_id),
    CONSTRAINT fk_email_changes_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
