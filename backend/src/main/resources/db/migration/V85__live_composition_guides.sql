CREATE TABLE live_composition_guides (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, plan_id BIGINT NOT NULL, step_id BIGINT NOT NULL,
 file_id BIGINT NOT NULL, task_id BIGINT NOT NULL UNIQUE, created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 FOREIGN KEY (plan_id) REFERENCES light_plans(id) ON DELETE CASCADE,
 FOREIGN KEY (step_id) REFERENCES light_plan_steps(id) ON DELETE CASCADE,
 FOREIGN KEY (file_id) REFERENCES stored_files(id),
 FOREIGN KEY (task_id) REFERENCES ai_tasks(id) ON DELETE CASCADE,
 KEY idx_live_composition_step (plan_id,step_id,id)
);
