CREATE TABLE image_deletion_queue (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 storage_key VARCHAR(512) NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_image_deletion_key (storage_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
