ALTER TABLE posts ADD COLUMN category VARCHAR(40) NOT NULL DEFAULT '', ADD COLUMN topic VARCHAR(80) NOT NULL DEFAULT '';
CREATE INDEX idx_posts_category ON posts (status, category, published_at, id);
CREATE INDEX idx_posts_topic ON posts (status, topic, published_at, id);
