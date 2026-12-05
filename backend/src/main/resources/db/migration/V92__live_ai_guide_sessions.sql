CREATE TABLE live_ai_guide_sessions (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 plan_id BIGINT NOT NULL,
 step_id BIGINT NOT NULL,
 user_id BIGINT NOT NULL,
 remaining_recognitions INT NOT NULL DEFAULT 3,
 status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
 expires_at DATETIME(6) NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 KEY idx_live_guide_active (plan_id,step_id,user_id,status),
 KEY idx_live_guide_expiry (status,expires_at),
 CONSTRAINT fk_live_guide_plan FOREIGN KEY (plan_id) REFERENCES light_plans(id),
 CONSTRAINT fk_live_guide_step FOREIGN KEY (step_id) REFERENCES light_plan_steps(id),
 CONSTRAINT fk_live_guide_user FOREIGN KEY (user_id) REFERENCES users(id),
 CONSTRAINT ck_live_guide_remaining CHECK (remaining_recognitions >= 0),
 CONSTRAINT ck_live_guide_status CHECK (status IN ('ACTIVE','EXPIRED','EXHAUSTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
