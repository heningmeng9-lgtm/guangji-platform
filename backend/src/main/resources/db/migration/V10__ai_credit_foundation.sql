CREATE TABLE ai_credit_accounts (
 user_id BIGINT NOT NULL PRIMARY KEY,
 available BIGINT NOT NULL DEFAULT 1,
 reserved BIGINT NOT NULL DEFAULT 0,
 updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 CONSTRAINT fk_credit_account_user FOREIGN KEY (user_id) REFERENCES users(id),
 CONSTRAINT ck_credit_account_nonnegative CHECK (available >= 0 AND reserved >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE ai_credit_ledger (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 user_id BIGINT NOT NULL,
 event_type VARCHAR(32) NOT NULL,
 available_delta BIGINT NOT NULL,
 reserved_delta BIGINT NOT NULL,
 reference_key VARCHAR(100) NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_credit_event (user_id, event_type, reference_key),
 KEY idx_credit_ledger_user (user_id, id),
 CONSTRAINT fk_credit_ledger_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
