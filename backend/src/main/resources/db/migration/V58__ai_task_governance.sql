ALTER TABLE ai_tasks ADD COLUMN retry_count INT NOT NULL DEFAULT 0;
CREATE TABLE ai_task_references (
 task_id BIGINT NOT NULL,
 knowledge_id BIGINT NOT NULL,
 knowledge_version INT NOT NULL,
 title VARCHAR(120) NOT NULL,
 PRIMARY KEY(task_id,knowledge_id),
 CONSTRAINT fk_ai_task_reference_task FOREIGN KEY(task_id) REFERENCES ai_tasks(id) ON DELETE CASCADE,
 CONSTRAINT fk_ai_task_reference_knowledge FOREIGN KEY(knowledge_id) REFERENCES knowledge_entries(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE ai_task_evaluations (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 task_id BIGINT NOT NULL,
 evaluator_id BIGINT NOT NULL,
 relevance_score TINYINT NULL,
 executable_score TINYINT NULL,
 citation_score TINYINT NULL,
 notes VARCHAR(2000) NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_ai_task_evaluator(task_id,evaluator_id),
 CONSTRAINT fk_ai_evaluation_task FOREIGN KEY(task_id) REFERENCES ai_tasks(id) ON DELETE CASCADE,
 CONSTRAINT fk_ai_evaluation_user FOREIGN KEY(evaluator_id) REFERENCES users(id),
 CONSTRAINT ck_ai_evaluation_relevance CHECK(relevance_score IS NULL OR relevance_score BETWEEN 1 AND 5),
 CONSTRAINT ck_ai_evaluation_executable CHECK(executable_score IS NULL OR executable_score BETWEEN 1 AND 5),
 CONSTRAINT ck_ai_evaluation_citation CHECK(citation_score IS NULL OR citation_score BETWEEN 1 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
