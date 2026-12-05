-- Independent camera sessions and works.  A work deliberately has no required
-- plan/step relationship so free shooting never changes legacy plan progress.
CREATE TABLE camera_sessions (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 user_id BIGINT NOT NULL,
 reference_type VARCHAR(24) NULL,
 reference_id BIGINT NULL,
 reference_version INT NULL,
 status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 expires_at DATETIME(6) NOT NULL,
 KEY idx_camera_sessions_user (user_id,status,expires_at),
 CONSTRAINT fk_camera_session_user FOREIGN KEY (user_id) REFERENCES users(id),
 CONSTRAINT ck_camera_session_status CHECK (status IN ('ACTIVE','CLOSED','EXPIRED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE works (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 owner_id BIGINT NOT NULL,
 file_id BIGINT NOT NULL,
 thumbnail_file_id BIGINT NULL,
 width INT NOT NULL,
 height INT NOT NULL,
 bytes BIGINT NOT NULL,
 source_type VARCHAR(24) NULL,
 source_id BIGINT NULL,
 source_version INT NULL,
 caption VARCHAR(500) NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 deleted_at DATETIME(6) NULL,
 KEY idx_works_owner (owner_id,deleted_at,id),
 CONSTRAINT fk_works_owner FOREIGN KEY (owner_id) REFERENCES users(id),
 CONSTRAINT fk_works_file FOREIGN KEY (file_id) REFERENCES stored_files(id),
 CONSTRAINT fk_works_thumbnail FOREIGN KEY (thumbnail_file_id) REFERENCES stored_files(id),
 CONSTRAINT ck_works_dimensions CHECK (width > 0 AND height > 0 AND bytes > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
