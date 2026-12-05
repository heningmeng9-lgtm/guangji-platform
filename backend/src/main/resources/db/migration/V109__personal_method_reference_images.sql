CREATE TABLE personal_method_reference_images (
 method_id BIGINT NOT NULL,
 version INT NOT NULL,
 task_id BIGINT NOT NULL,
 storage_key VARCHAR(255) NULL,
 mime_type VARCHAR(40) NULL,
 PRIMARY KEY (method_id, version),
 UNIQUE KEY uk_method_reference_task (task_id),
 CONSTRAINT fk_method_reference_version FOREIGN KEY (method_id, version)
  REFERENCES personal_photo_method_versions(method_id, version) ON DELETE CASCADE,
 CONSTRAINT fk_method_reference_task FOREIGN KEY (task_id) REFERENCES ai_tasks(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
