-- A method task can pause once for a bounded clarification without creating a
-- second chargeable task.  The existing task remains the audit/credit owner.
ALTER TABLE ai_tasks DROP CHECK ck_ai_task_status;
ALTER TABLE ai_tasks ADD CONSTRAINT ck_ai_task_status CHECK (status IN ('QUEUED','RUNNING','NEEDS_INPUT','SUCCEEDED','FAILED','TIMEOUT','CANCELLED'));

CREATE TABLE ai_method_task_questions (
 task_id BIGINT NOT NULL,
 question_id VARCHAR(32) NOT NULL,
 question_text VARCHAR(300) NOT NULL,
 options_json JSON NULL,
 answer_text VARCHAR(100) NULL,
 position INT NOT NULL,
 PRIMARY KEY (task_id, question_id),
 CONSTRAINT fk_ai_method_task_question_task FOREIGN KEY (task_id) REFERENCES ai_tasks(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
