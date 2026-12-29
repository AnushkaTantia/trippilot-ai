-- Who agreed to which version of the terms and the privacy policy, and when. Never changed, so it is a proof.
CREATE TABLE consents (
    user_id BIGINT NOT NULL,
    version VARCHAR(20) NOT NULL,
    -- In UTC
    agreed_at DATETIME NOT NULL,

    CONSTRAINT pk_consents PRIMARY KEY (user_id, version),
    CONSTRAINT fk_consents_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- Empty only for forms that were filled in before this version.
ALTER TABLE registrations
    ADD COLUMN policies_version VARCHAR(20),
    ADD COLUMN agreed_at DATETIME;

CREATE TABLE contact_messages (
    id BIGINT NOT NULL AUTO_INCREMENT,
    reference VARCHAR(12) NOT NULL,
    -- Empty for visitors
    user_id BIGINT,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(255) NOT NULL,
    topic VARCHAR(20) NOT NULL,
    message VARCHAR(2000) NOT NULL,
    created_at DATETIME NOT NULL,

    CONSTRAINT pk_contact_messages PRIMARY KEY (id),
    CONSTRAINT uq_contact_messages_reference UNIQUE (reference),
    CONSTRAINT fk_contact_messages_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX idx_contact_messages_created ON contact_messages(created_at);
