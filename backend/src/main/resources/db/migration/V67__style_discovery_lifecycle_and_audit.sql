ALTER TABLE photo_styles
  ADD COLUMN light_time VARCHAR(32) NULL AFTER device,
  ADD COLUMN theme VARCHAR(80) NULL AFTER light_time;

CREATE TABLE content_audit_logs (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 content_type VARCHAR(16) NOT NULL,
 content_id BIGINT NOT NULL,
 action VARCHAR(32) NOT NULL,
 actor_id BIGINT NOT NULL,
 detail VARCHAR(1000) NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 KEY idx_content_audit_target(content_type,content_id,id),
 CONSTRAINT fk_content_audit_actor FOREIGN KEY(actor_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE light_plan_status_logs (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 plan_id BIGINT NOT NULL,
 from_status VARCHAR(16) NOT NULL,
 to_status VARCHAR(16) NOT NULL,
 actor_id BIGINT NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 KEY idx_plan_status_log(plan_id,id),
 CONSTRAINT fk_plan_status_plan FOREIGN KEY(plan_id) REFERENCES light_plans(id) ON DELETE CASCADE,
 CONSTRAINT fk_plan_status_actor FOREIGN KEY(actor_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
