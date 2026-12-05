CREATE TABLE verified_emails (
 user_id BIGINT NOT NULL PRIMARY KEY,
 email VARCHAR(190) NOT NULL,
 verified_at DATETIME(6) NOT NULL,
 UNIQUE KEY uk_verified_email (email),
 CONSTRAINT fk_verified_email_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE email_verification_tokens (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 user_id BIGINT NOT NULL,
 purpose VARCHAR(16) NOT NULL,
 email VARCHAR(190) NOT NULL,
 token_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 expires_at DATETIME(6) NOT NULL,
 consumed_at DATETIME(6) NULL,
 UNIQUE KEY uk_email_token_hash (token_hash),
 KEY idx_email_token_user (user_id,purpose),
 CONSTRAINT fk_email_token_user FOREIGN KEY (user_id) REFERENCES users(id),
 CONSTRAINT ck_email_token_purpose CHECK (purpose IN ('BIND','RESET'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
