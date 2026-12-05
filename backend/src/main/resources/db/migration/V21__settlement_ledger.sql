CREATE TABLE settlement_entries (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 order_type VARCHAR(16) NOT NULL,
 order_id BIGINT NOT NULL,
 creator_id BIGINT NOT NULL,
 amount_minor BIGINT NOT NULL,
 commission_minor BIGINT NOT NULL,
 creator_amount_minor BIGINT NOT NULL,
 commission_bps INT NOT NULL,
 rule_version VARCHAR(80) NOT NULL,
 created_by BIGINT NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_settlement_order (order_type,order_id),
 KEY idx_settlement_creator (creator_id,id),
 CONSTRAINT fk_settlement_creator FOREIGN KEY (creator_id) REFERENCES users(id),
 CONSTRAINT fk_settlement_actor FOREIGN KEY (created_by) REFERENCES users(id),
 CONSTRAINT ck_settlement_type CHECK (order_type IN ('BOOKING','GUIDE')),
 CONSTRAINT ck_settlement_bps CHECK (commission_bps BETWEEN 0 AND 10000),
 CONSTRAINT ck_settlement_amounts CHECK (amount_minor >= 0 AND commission_minor >= 0 AND creator_amount_minor >= 0 AND amount_minor = commission_minor + creator_amount_minor)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE settlement_events (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 settlement_id BIGINT NOT NULL,
 event_type VARCHAR(16) NOT NULL,
 amount_delta BIGINT NOT NULL,
 commission_delta BIGINT NOT NULL,
 creator_amount_delta BIGINT NOT NULL,
 actor_id BIGINT NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_settlement_event (settlement_id,event_type),
 CONSTRAINT fk_settlement_event_entry FOREIGN KEY (settlement_id) REFERENCES settlement_entries(id),
 CONSTRAINT fk_settlement_event_actor FOREIGN KEY (actor_id) REFERENCES users(id),
 CONSTRAINT ck_settlement_event_type CHECK (event_type IN ('ACCRUAL','REVERSAL'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
