CREATE TABLE processed_events (
    event_id VARCHAR(36) NOT NULL PRIMARY KEY,
    processed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE notifications (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    recipient VARCHAR(255) NOT NULL,
    trip_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    -- Reminders are stored in advance and stay hidden until then. All times are in UTC.
    visible_at DATETIME NOT NULL,
    is_reminder BOOLEAN NOT NULL DEFAULT FALSE,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    email_status VARCHAR(10) NOT NULL DEFAULT 'PENDING',
    email_attempts INT NOT NULL DEFAULT 0
);
CREATE INDEX idx_notifications_recipient ON notifications(recipient, visible_at);
CREATE INDEX idx_notifications_email ON notifications(email_status, visible_at);
