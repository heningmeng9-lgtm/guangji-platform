-- Durable, private assistant history.  Public knowledge remains the only retrieval corpus.
CREATE TABLE photo_assistant_conversations (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 user_id BIGINT NOT NULL,
 title VARCHAR(160) NOT NULL,
 context_json JSON NULL,
 deleted_at DATETIME(6) NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 CONSTRAINT fk_assistant_conversation_user FOREIGN KEY (user_id) REFERENCES users(id),
 KEY idx_assistant_conversation_user (user_id,deleted_at,updated_at,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE photo_assistant_messages (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 conversation_id BIGINT NOT NULL,
 role VARCHAR(16) NOT NULL,
 question_text TEXT NULL,
 content_json JSON NULL,
 task_id BIGINT NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'SUCCEEDED',
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 CONSTRAINT fk_assistant_message_conversation FOREIGN KEY (conversation_id) REFERENCES photo_assistant_conversations(id) ON DELETE CASCADE,
 CONSTRAINT fk_assistant_message_task FOREIGN KEY (task_id) REFERENCES ai_tasks(id),
 CONSTRAINT ck_assistant_message_role CHECK (role IN ('USER','ASSISTANT')),
 KEY idx_assistant_message_conversation (conversation_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE photo_assistant_message_references (
 message_id BIGINT NOT NULL,
 knowledge_id BIGINT NOT NULL,
 knowledge_version INT NOT NULL,
 title VARCHAR(120) NOT NULL,
 url VARCHAR(500) NULL,
 PRIMARY KEY (message_id,knowledge_id),
 CONSTRAINT fk_assistant_reference_message FOREIGN KEY (message_id) REFERENCES photo_assistant_messages(id) ON DELETE CASCADE,
 CONSTRAINT fk_assistant_reference_knowledge FOREIGN KEY (knowledge_id) REFERENCES knowledge_entries(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
