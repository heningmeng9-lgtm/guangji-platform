CREATE TABLE credit_packages (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 code VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 title VARCHAR(80) NOT NULL,
 credits INT NOT NULL,
 price_minor BIGINT NOT NULL,
 currency CHAR(3) CHARACTER SET ascii NOT NULL DEFAULT 'CNY',
 sort_order INT NOT NULL DEFAULT 0,
 enabled BOOLEAN NOT NULL DEFAULT TRUE,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_credit_package_code (code),
 CONSTRAINT ck_credit_package_credits CHECK (credits > 0),
 CONSTRAINT ck_credit_package_price CHECK (price_minor > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE credit_orders (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 buyer_id BIGINT NOT NULL,
 package_id BIGINT NOT NULL,
 idempotency_key VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 package_code_snapshot VARCHAR(40) CHARACTER SET ascii NOT NULL,
 title_snapshot VARCHAR(80) NOT NULL,
 credits_snapshot INT NOT NULL,
 price_minor BIGINT NOT NULL,
 currency CHAR(3) CHARACTER SET ascii NOT NULL DEFAULT 'CNY',
 status VARCHAR(24) NOT NULL,
 expires_at DATETIME(6) NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 paid_at DATETIME(6) NULL,
 UNIQUE KEY uk_credit_order_key (buyer_id,idempotency_key),
 KEY idx_credit_orders_buyer (buyer_id,id),
 KEY idx_credit_orders_pending (buyer_id,package_id,status),
 KEY idx_credit_orders_expiry (status,expires_at),
 CONSTRAINT fk_credit_order_buyer FOREIGN KEY (buyer_id) REFERENCES users(id),
 CONSTRAINT fk_credit_order_package FOREIGN KEY (package_id) REFERENCES credit_packages(id),
 CONSTRAINT ck_credit_order_credits CHECK (credits_snapshot > 0),
 CONSTRAINT ck_credit_order_price CHECK (price_minor > 0),
 CONSTRAINT ck_credit_order_status CHECK (status IN ('PENDING_PAYMENT','PAID','CANCELLED','EXPIRED','REFUNDED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE credit_sandbox_payments (
 order_id BIGINT NOT NULL PRIMARY KEY,
 buyer_id BIGINT NOT NULL,
 amount_minor BIGINT NOT NULL,
 currency CHAR(3) CHARACTER SET ascii NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 CONSTRAINT fk_credit_sandbox_payment_order FOREIGN KEY (order_id) REFERENCES credit_orders(id),
 CONSTRAINT fk_credit_sandbox_payment_buyer FOREIGN KEY (buyer_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 本地沙箱演示套餐；正式价格和上架状态由运营配置管理。
INSERT INTO credit_packages(code,title,credits,price_minor,sort_order) VALUES
 ('SANDBOX_STARTER_5','灵感体验包',5,990,10),
 ('SANDBOX_CREATOR_20','灵感创作包',20,2990,20),
 ('SANDBOX_STUDIO_60','灵感工作室包',60,7990,30);
