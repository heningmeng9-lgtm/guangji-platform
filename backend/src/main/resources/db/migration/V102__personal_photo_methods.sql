-- Private, versioned photo methods.  Legacy light_plans remain untouched.
CREATE TABLE personal_photo_methods (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id BIGINT NOT NULL,
 title VARCHAR(160) NOT NULL,
 goal VARCHAR(1000) NOT NULL,
 current_version INT NOT NULL DEFAULT 1,
 cover_file_id BIGINT NULL,
 deleted_at DATETIME(6) NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 CONSTRAINT fk_personal_method_owner FOREIGN KEY (owner_id) REFERENCES users(id),
 KEY idx_personal_method_owner_updated (owner_id, deleted_at, updated_at, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE personal_photo_method_versions (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 method_id BIGINT NOT NULL,
 version INT NOT NULL,
 origin VARCHAR(16) NOT NULL,
 content_json JSON NOT NULL,
 assumptions_json JSON NOT NULL,
 source_task_id BIGINT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 CONSTRAINT fk_personal_method_version_method FOREIGN KEY (method_id) REFERENCES personal_photo_methods(id) ON DELETE CASCADE,
 CONSTRAINT fk_personal_method_version_task FOREIGN KEY (source_task_id) REFERENCES ai_tasks(id),
 CONSTRAINT uk_personal_method_version UNIQUE (method_id, version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE personal_photo_method_sources (
 method_id BIGINT NOT NULL,
 version INT NOT NULL,
 inspiration_id BIGINT NULL,
 snapshot_json JSON NOT NULL,
 position INT NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY (method_id, version, position),
 CONSTRAINT fk_personal_method_source_method FOREIGN KEY (method_id) REFERENCES personal_photo_methods(id) ON DELETE CASCADE,
 CONSTRAINT fk_personal_method_source_inspiration FOREIGN KEY (inspiration_id) REFERENCES inspirations(id) ON DELETE SET NULL,
 KEY idx_personal_method_source_inspiration (inspiration_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE ai_method_task_inspirations (
 task_id BIGINT NOT NULL,
 inspiration_id BIGINT NULL,
 snapshot_json JSON NOT NULL,
 position INT NOT NULL,
 PRIMARY KEY (task_id, position),
 CONSTRAINT fk_ai_method_task_inspiration_task FOREIGN KEY (task_id) REFERENCES ai_tasks(id) ON DELETE CASCADE,
 CONSTRAINT fk_ai_method_task_inspiration_inspiration FOREIGN KEY (inspiration_id) REFERENCES inspirations(id) ON DELETE SET NULL,
 KEY idx_ai_method_task_inspiration (inspiration_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
