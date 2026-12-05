ALTER TABLE live_plan_media ADD COLUMN step_id BIGINT NULL AFTER file_id, ADD KEY idx_live_plan_media_step (plan_id,step_id), ADD CONSTRAINT fk_live_plan_media_step FOREIGN KEY (step_id) REFERENCES light_plan_steps(id) ON DELETE SET NULL;
ALTER TABLE light_plan_shares ADD COLUMN max_visits INT NULL AFTER expires_at, ADD COLUMN visit_count INT NOT NULL DEFAULT 0 AFTER max_visits;
