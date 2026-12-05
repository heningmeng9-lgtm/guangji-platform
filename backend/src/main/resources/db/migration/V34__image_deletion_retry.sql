ALTER TABLE image_deletion_queue
 ADD COLUMN attempts INT NOT NULL DEFAULT 0,
 ADD COLUMN next_attempt_at DATETIME(6) NULL,
 ADD COLUMN last_error VARCHAR(255) NULL,
 ADD INDEX idx_image_deletion_retry (next_attempt_at, id);
