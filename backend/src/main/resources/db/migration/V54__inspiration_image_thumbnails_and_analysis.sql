ALTER TABLE inspiration_images ADD COLUMN thumbnail_file_id BIGINT NULL,
  ADD CONSTRAINT fk_inspiration_image_thumbnail FOREIGN KEY (thumbnail_file_id) REFERENCES stored_files(id);

CREATE TABLE inspiration_image_analysis_tasks (
 task_id BIGINT NOT NULL PRIMARY KEY,
 inspiration_id BIGINT NOT NULL,
 file_id BIGINT NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 KEY idx_inspiration_analysis (inspiration_id, task_id),
 CONSTRAINT fk_inspiration_analysis_task FOREIGN KEY (task_id) REFERENCES ai_tasks(id) ON DELETE CASCADE,
 CONSTRAINT fk_inspiration_analysis_inspiration FOREIGN KEY (inspiration_id) REFERENCES inspirations(id) ON DELETE CASCADE,
 CONSTRAINT fk_inspiration_analysis_file FOREIGN KEY (file_id) REFERENCES stored_files(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
