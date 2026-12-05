CREATE TABLE user_follows (
 follower_id BIGINT NOT NULL,
 followed_id BIGINT NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY (follower_id, followed_id),
 KEY idx_follows_target (followed_id, follower_id),
 CONSTRAINT fk_follow_follower FOREIGN KEY (follower_id) REFERENCES users(id),
 CONSTRAINT fk_follow_followed FOREIGN KEY (followed_id) REFERENCES users(id),
 CONSTRAINT ck_follow_not_self CHECK (follower_id <> followed_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
