CREATE TABLE photo_style_revisions (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 style_id BIGINT NOT NULL,
 version INT NOT NULL,
 action VARCHAR(32) NOT NULL,
 snapshot LONGTEXT NOT NULL,
 actor_id BIGINT NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_style_revision(style_id,version),
 KEY idx_style_revision(style_id,id),
 CONSTRAINT fk_style_revision_style FOREIGN KEY(style_id) REFERENCES photo_styles(id) ON DELETE CASCADE,
 CONSTRAINT fk_style_revision_actor FOREIGN KEY(actor_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
