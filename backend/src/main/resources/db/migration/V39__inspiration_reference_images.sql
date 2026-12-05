CREATE TABLE inspiration_reference_images (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 task_id BIGINT NOT NULL,
 user_id BIGINT NOT NULL,
 file_id BIGINT NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_inspiration_reference_task (task_id),
 UNIQUE KEY uk_inspiration_reference_file (file_id),
 KEY idx_inspiration_reference_user (user_id,id),
 CONSTRAINT fk_inspiration_reference_task FOREIGN KEY (task_id) REFERENCES ai_tasks(id),
 CONSTRAINT fk_inspiration_reference_user FOREIGN KEY (user_id) REFERENCES users(id),
 CONSTRAINT fk_inspiration_reference_file FOREIGN KEY (file_id) REFERENCES stored_files(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
