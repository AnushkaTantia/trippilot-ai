-- Messages from the contact form go to the operator, who can answer the writer directly.
ALTER TABLE notifications MODIFY COLUMN message VARCHAR(3000) NOT NULL;
ALTER TABLE notifications ADD COLUMN reply_to VARCHAR(255);
