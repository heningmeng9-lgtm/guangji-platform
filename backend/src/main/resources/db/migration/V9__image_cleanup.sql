ALTER TABLE stored_files ADD COLUMN detached_at DATETIME(6) NULL;
CREATE INDEX idx_stored_files_cleanup ON stored_files (purpose, detached_at, id);
