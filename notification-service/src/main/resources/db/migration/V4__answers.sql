-- An answer to somebody who wrote to us repeats what they wrote.
ALTER TABLE notifications MODIFY COLUMN message VARCHAR(5000) NOT NULL;
