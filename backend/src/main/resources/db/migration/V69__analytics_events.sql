CREATE TABLE analytics_events (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 user_id BIGINT NULL,
 event_name VARCHAR(64) NOT NULL,
 path VARCHAR(500) NULL,
 metadata_json VARCHAR(1000) NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 KEY idx_analytics_event (event_name, created_at),
 KEY idx_analytics_user (user_id, created_at),
 CONSTRAINT fk_analytics_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
