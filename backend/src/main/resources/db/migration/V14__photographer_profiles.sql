CREATE TABLE photographer_profiles (
 user_id BIGINT NOT NULL PRIMARY KEY,
 display_name VARCHAR(80) NOT NULL,
 city VARCHAR(80) NOT NULL,
 styles VARCHAR(200) NOT NULL,
 service_area VARCHAR(200) NOT NULL,
 introduction VARCHAR(2000) NOT NULL,
 visible BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 CONSTRAINT fk_photographer_user FOREIGN KEY (user_id) REFERENCES users(id),
 KEY idx_photographer_city (visible,city,user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
