ALTER TABLE ai_tasks DROP CHECK ck_ai_task_status;
ALTER TABLE ai_tasks ADD CONSTRAINT ck_ai_task_status CHECK (status IN ('QUEUED','RUNNING','SUCCEEDED','FAILED','TIMEOUT','CANCELLED'));
