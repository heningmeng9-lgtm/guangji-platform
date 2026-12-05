CREATE TABLE guide_versions (
 guide_id BIGINT NOT NULL,
 version INT NOT NULL,
 title VARCHAR(160) NOT NULL,
 description VARCHAR(1000) NOT NULL,
 body MEDIUMTEXT NOT NULL,
 price_minor BIGINT NOT NULL,
 copyright_notice VARCHAR(500) NOT NULL,
 license_terms VARCHAR(1000) NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY (guide_id,version),
 CONSTRAINT fk_guide_version_guide FOREIGN KEY (guide_id) REFERENCES photography_guides(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO guide_versions(guide_id,version,title,description,body,price_minor,copyright_notice,license_terms)
SELECT id,1,title,description,body,price_minor,copyright_notice,license_terms FROM photography_guides WHERE status='PUBLISHED';

CREATE TABLE guide_orders (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 buyer_id BIGINT NOT NULL,
 guide_id BIGINT NOT NULL,
 guide_version INT NOT NULL,
 idempotency_key VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 title_snapshot VARCHAR(160) NOT NULL,
 price_minor BIGINT NOT NULL,
 currency CHAR(3) CHARACTER SET ascii NOT NULL DEFAULT 'CNY',
 license_snapshot VARCHAR(1000) NOT NULL,
 status VARCHAR(24) NOT NULL,
 expires_at DATETIME(6) NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 paid_at DATETIME(6) NULL,
 UNIQUE KEY uk_guide_order_key (buyer_id,idempotency_key),
 KEY idx_guide_orders_buyer (buyer_id,id),
 KEY idx_guide_orders_pending (buyer_id,guide_id,status),
 KEY idx_guide_orders_expiry (status,expires_at),
 CONSTRAINT fk_guide_order_buyer FOREIGN KEY (buyer_id) REFERENCES users(id),
 CONSTRAINT fk_guide_order_version FOREIGN KEY (guide_id,guide_version) REFERENCES guide_versions(guide_id,version),
 CONSTRAINT ck_guide_order_status CHECK (status IN ('PENDING_PAYMENT','PAID','CANCELLED','EXPIRED','REFUNDED')),
 CONSTRAINT ck_guide_order_amount CHECK (price_minor>0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE guide_entitlements (
 buyer_id BIGINT NOT NULL,
 guide_id BIGINT NOT NULL,
 guide_version INT NOT NULL,
 order_id BIGINT NOT NULL,
 status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY (buyer_id,guide_id), UNIQUE KEY uk_guide_entitlement_order (order_id),
 CONSTRAINT fk_guide_entitlement_buyer FOREIGN KEY (buyer_id) REFERENCES users(id),
 CONSTRAINT fk_guide_entitlement_version FOREIGN KEY (guide_id,guide_version) REFERENCES guide_versions(guide_id,version),
 CONSTRAINT fk_guide_entitlement_order FOREIGN KEY (order_id) REFERENCES guide_orders(id),
 CONSTRAINT ck_guide_entitlement_status CHECK (status IN ('ACTIVE','REVOKED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE guide_sandbox_payments (
 order_id BIGINT NOT NULL PRIMARY KEY,
 amount_minor BIGINT NOT NULL,
 currency CHAR(3) CHARACTER SET ascii NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 CONSTRAINT fk_guide_payment_order FOREIGN KEY (order_id) REFERENCES guide_orders(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
