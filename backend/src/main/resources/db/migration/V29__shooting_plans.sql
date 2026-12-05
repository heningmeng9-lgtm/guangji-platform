CREATE TABLE shooting_plans (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 user_id BIGINT NOT NULL,
 source_task_id BIGINT NOT NULL,
 title VARCHAR(160) NOT NULL,
 source_result MEDIUMTEXT NOT NULL,
 version INT NOT NULL DEFAULT 1,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_plan_user_task (user_id,source_task_id),
 KEY idx_plan_user (user_id,id),
 CONSTRAINT fk_plan_user FOREIGN KEY (user_id) REFERENCES users(id),
 CONSTRAINT fk_plan_task FOREIGN KEY (source_task_id) REFERENCES ai_tasks(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE shooting_plan_steps (
 plan_id BIGINT NOT NULL,
 position INT NOT NULL,
 content VARCHAR(500) NOT NULL,
 completed BOOLEAN NOT NULL DEFAULT FALSE,
 PRIMARY KEY (plan_id,position),
 CONSTRAINT fk_plan_step_plan FOREIGN KEY (plan_id) REFERENCES shooting_plans(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
