CREATE TABLE user_notifications (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 user_id BIGINT NOT NULL,
 event_key VARCHAR(160) NOT NULL,
 title VARCHAR(160) NOT NULL,
 body VARCHAR(500) NOT NULL,
 target_path VARCHAR(240) NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 read_at DATETIME(6) NULL,
 UNIQUE KEY uk_notification_event (user_id,event_key),
 KEY idx_notification_user (user_id,id),
 CONSTRAINT fk_notification_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
