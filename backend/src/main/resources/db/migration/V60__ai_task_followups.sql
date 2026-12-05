CREATE TABLE ai_task_followups (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 task_id BIGINT NOT NULL,
 user_id BIGINT NOT NULL,
 question VARCHAR(300) NOT NULL,
 answer VARCHAR(1000) NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 answered_at DATETIME(6) NULL,
 KEY idx_ai_followup_task(task_id,id),
 CONSTRAINT fk_ai_followup_task FOREIGN KEY(task_id) REFERENCES ai_tasks(id) ON DELETE CASCADE,
 CONSTRAINT fk_ai_followup_user FOREIGN KEY(user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- A clarification regenerates the same draft and must not reserve or consume a
-- second credit.  Keeping this state on the task also lets the expiry sweeper
-- settle the two execution modes correctly.
ALTER TABLE ai_tasks ADD COLUMN billing_reserved TINYINT(1) NOT NULL DEFAULT 1;
