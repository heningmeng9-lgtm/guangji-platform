CREATE TABLE live_collaboration (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, plan_id BIGINT NOT NULL, token_hash CHAR(64) NOT NULL UNIQUE,
 current_step_id BIGINT NULL, expires_at DATETIME(6) NOT NULL, revoked_at DATETIME(6) NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 FOREIGN KEY (plan_id) REFERENCES light_plans(id) ON DELETE CASCADE,
 FOREIGN KEY (current_step_id) REFERENCES light_plan_steps(id) ON DELETE SET NULL,
 KEY idx_live_collaboration_plan (plan_id)
);
CREATE TABLE live_collaboration_feedback (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, collaboration_id BIGINT NOT NULL, step_id BIGINT NOT NULL,
 kind VARCHAR(20) NOT NULL, created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 FOREIGN KEY (collaboration_id) REFERENCES live_collaboration(id) ON DELETE CASCADE,
 FOREIGN KEY (step_id) REFERENCES light_plan_steps(id) ON DELETE CASCADE
);
