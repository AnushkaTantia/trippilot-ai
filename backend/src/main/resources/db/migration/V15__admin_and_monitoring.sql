-- What the people who run TripPilot did, for whom and why. All times in this file are in UTC.
CREATE TABLE admin_actions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    -- Empty once that account is deleted
    admin_id BIGINT,
    action VARCHAR(30) NOT NULL,
    user_id BIGINT,
    checkout_id BIGINT,
    amount DECIMAL(12, 2),
    reason VARCHAR(500),
    created_at DATETIME NOT NULL,

    CONSTRAINT pk_admin_actions PRIMARY KEY (id),
    CONSTRAINT fk_admin_actions_admin FOREIGN KEY (admin_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_admin_actions_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_admin_actions_checkout FOREIGN KEY (checkout_id) REFERENCES checkouts(id) ON DELETE SET NULL
);

-- Money that is paid back although the rules do not ask for it
ALTER TABLE checkouts ADD COLUMN goodwill DECIMAL(12, 2) NOT NULL DEFAULT 0;

-- A message is open until somebody answers it or closes it.
ALTER TABLE contact_messages
    ADD COLUMN answer VARCHAR(2000),
    ADD COLUMN closed_at DATETIME;

-- Mistakes of the software. The same mistake has one row, however often it happens.
CREATE TABLE app_errors (
    id BIGINT NOT NULL AUTO_INCREMENT,
    fingerprint CHAR(64) NOT NULL,
    -- SERVER or BROWSER
    source VARCHAR(10) NOT NULL,
    type VARCHAR(150) NOT NULL,
    place VARCHAR(250) NOT NULL,
    message VARCHAR(500) NOT NULL,
    stack VARCHAR(6000) NOT NULL,
    -- Finds the lines of this request in the logs
    request_id VARCHAR(64),
    times INT NOT NULL DEFAULT 1,
    first_seen_at DATETIME NOT NULL,
    last_seen_at DATETIME NOT NULL,
    -- When it became a problem: the first time, or the first time after it was solved
    noticed_at DATETIME NOT NULL,
    solved_at DATETIME,

    CONSTRAINT pk_app_errors PRIMARY KEY (id),
    CONSTRAINT uq_app_errors_fingerprint UNIQUE (fingerprint)
);

-- How many requests there were in every five minutes
CREATE TABLE request_counts (
    started_at DATETIME NOT NULL,
    requests INT NOT NULL,
    errors INT NOT NULL,
    slow INT NOT NULL,
    refused INT NOT NULL,

    CONSTRAINT pk_request_counts PRIMARY KEY (started_at)
);

-- One row for each thing that is watched, as soon as it went wrong once
CREATE TABLE alarms (
    name VARCHAR(60) NOT NULL,
    title VARCHAR(150) NOT NULL,
    text VARCHAR(500) NOT NULL,
    started_at DATETIME NOT NULL,
    ended_at DATETIME,
    -- So that something that comes and goes does not send an email each time
    told_at DATETIME,

    CONSTRAINT pk_alarms PRIMARY KEY (name)
);

-- The newest cost that a trip had when somebody joined it. Empty if there was none.
ALTER TABLE trip_members
    ADD COLUMN earlier_costs_until BIGINT,
    -- Whether somebody has decided about sharing these costs
    ADD COLUMN earlier_costs_decided BOOLEAN NOT NULL DEFAULT FALSE;
