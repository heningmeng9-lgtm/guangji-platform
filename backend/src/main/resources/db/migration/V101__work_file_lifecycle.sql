-- Existing soft-deleted works must also enter the detached-file retention path.
UPDATE stored_files f
JOIN works w ON (f.id = w.file_id OR f.id = w.thumbnail_file_id)
SET f.detached_at = UTC_TIMESTAMP(6)
WHERE w.deleted_at IS NOT NULL AND f.detached_at IS NULL;

CREATE INDEX idx_stored_files_owner_cleanup ON stored_files (owner_id, detached_at, purpose);
