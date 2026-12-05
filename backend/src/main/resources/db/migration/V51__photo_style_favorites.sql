CREATE TABLE photo_style_favorites (
  user_id BIGINT NOT NULL,
  style_id BIGINT NOT NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY(user_id, style_id),
  CONSTRAINT fk_style_favorite_user FOREIGN KEY(user_id) REFERENCES users(id),
  CONSTRAINT fk_style_favorite_style FOREIGN KEY(style_id) REFERENCES photo_styles(id) ON DELETE CASCADE
);
