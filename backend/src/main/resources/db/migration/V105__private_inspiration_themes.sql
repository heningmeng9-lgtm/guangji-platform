-- V1.3: inspirations remain the source of truth; themes are private links only.
ALTER TABLE inspirations ADD COLUMN source_type VARCHAR(24) NOT NULL DEFAULT 'TEXT',
  ADD COLUMN source_ref VARCHAR(255) NULL;

CREATE TABLE inspiration_themes (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 user_id BIGINT NOT NULL,
 name VARCHAR(160) NOT NULL,
 ai_summary VARCHAR(1000) NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 CONSTRAINT fk_inspiration_theme_user FOREIGN KEY (user_id) REFERENCES users(id),
 KEY idx_inspiration_theme_user_updated (user_id, updated_at, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE inspiration_theme_inspirations (
 theme_id BIGINT NOT NULL,
 inspiration_id BIGINT NOT NULL,
 position INT NOT NULL DEFAULT 0,
 source VARCHAR(16) NOT NULL DEFAULT 'MANUAL',
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY(theme_id, inspiration_id),
 CONSTRAINT fk_theme_inspiration_theme FOREIGN KEY (theme_id) REFERENCES inspiration_themes(id) ON DELETE CASCADE,
 CONSTRAINT fk_theme_inspiration_inspiration FOREIGN KEY (inspiration_id) REFERENCES inspirations(id) ON DELETE CASCADE,
 KEY idx_theme_inspiration_inspiration (inspiration_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
