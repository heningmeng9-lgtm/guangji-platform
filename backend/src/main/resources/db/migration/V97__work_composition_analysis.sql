-- A work can request a durable, user-owned composition critique without
-- duplicating the original image or making it public/searchable.
CREATE TABLE work_analysis_tasks (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 work_id BIGINT NOT NULL,
 task_id BIGINT NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 UNIQUE KEY uq_work_analysis_task (work_id,task_id),
 KEY idx_work_analysis_work (work_id,id),
 CONSTRAINT fk_work_analysis_work FOREIGN KEY (work_id) REFERENCES works(id),
 CONSTRAINT fk_work_analysis_task FOREIGN KEY (task_id) REFERENCES ai_tasks(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
