ALTER TABLE ai_tasks MODIFY COLUMN scene VARCHAR(2000) NOT NULL;
ALTER TABLE ai_tasks ADD COLUMN applied_request_id BIGINT NULL;
ALTER TABLE ai_tasks ADD UNIQUE KEY uk_ai_tasks_applied_request (applied_request_id);
