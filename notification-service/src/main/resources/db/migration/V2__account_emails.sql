-- Emails about an account belong to no trip. They are only sent, never shown in the app, and deleted afterwards.
ALTER TABLE notifications MODIFY COLUMN trip_id BIGINT NULL;

-- After a failure we wait longer and longer before the next try. In UTC.
ALTER TABLE notifications ADD COLUMN email_retry_at DATETIME NULL;
