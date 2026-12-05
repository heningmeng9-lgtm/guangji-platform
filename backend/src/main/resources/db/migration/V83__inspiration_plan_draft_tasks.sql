CREATE TABLE inspiration_plan_draft_tasks (
 task_id BIGINT NOT NULL,
 inspiration_id BIGINT NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY (task_id, inspiration_id),
 CONSTRAINT fk_inspiration_plan_draft_task FOREIGN KEY (task_id) REFERENCES ai_tasks(id) ON DELETE CASCADE,
 CONSTRAINT fk_inspiration_plan_draft_inspiration FOREIGN KEY (inspiration_id) REFERENCES inspirations(id) ON DELETE CASCADE,
 KEY idx_inspiration_plan_draft_inspiration (inspiration_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
