CREATE TABLE post_tags (
 post_id BIGINT NOT NULL,
 tag VARCHAR(40) NOT NULL,
 PRIMARY KEY (post_id,tag),
 KEY idx_post_tags_tag (tag,post_id),
 CONSTRAINT fk_post_tag_post FOREIGN KEY (post_id) REFERENCES posts(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
