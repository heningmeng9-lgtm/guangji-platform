CREATE TABLE live_collaboration_messages (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 collaboration_id BIGINT NOT NULL,
 sender_role VARCHAR(20) NOT NULL,
 body VARCHAR(500) NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 CONSTRAINT ck_live_collaboration_message_sender CHECK (sender_role IN ('PHOTOGRAPHER','COMPANION')),
 FOREIGN KEY (collaboration_id) REFERENCES live_collaboration(id) ON DELETE CASCADE,
 KEY idx_live_collaboration_messages (collaboration_id,id)
);
