CREATE TABLE booking_orders (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 buyer_id BIGINT NOT NULL,
 creator_id BIGINT NOT NULL,
 service_id BIGINT NOT NULL,
 service_version INT NOT NULL,
 availability_id BIGINT NOT NULL,
 idempotency_key VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 price_minor BIGINT NOT NULL,
 currency CHAR(3) CHARACTER SET ascii NOT NULL DEFAULT 'CNY',
 service_snapshot JSON NOT NULL,
 starts_at DATETIME(6) NOT NULL,
 ends_at DATETIME(6) NOT NULL,
 status VARCHAR(24) NOT NULL,
 expires_at DATETIME(6) NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 paid_at DATETIME(6) NULL,
 UNIQUE KEY uk_booking_idempotency (buyer_id,idempotency_key),
 KEY idx_booking_buyer (buyer_id,id), KEY idx_booking_creator (creator_id,id),
 KEY idx_booking_expiry (status,expires_at),
 CONSTRAINT fk_booking_buyer FOREIGN KEY (buyer_id) REFERENCES users(id),
 CONSTRAINT fk_booking_creator FOREIGN KEY (creator_id) REFERENCES users(id),
 CONSTRAINT fk_booking_version FOREIGN KEY (service_id,service_version) REFERENCES photography_service_versions(service_id,version),
 CONSTRAINT fk_booking_slot FOREIGN KEY (availability_id) REFERENCES photographer_availability(id),
 CONSTRAINT ck_booking_price CHECK (price_minor >= 0),
 CONSTRAINT ck_booking_status CHECK (status IN ('PENDING_PAYMENT','BOOKED','CANCELLED','EXPIRED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE sandbox_payments (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 order_id BIGINT NOT NULL,
 buyer_id BIGINT NOT NULL,
 amount_minor BIGINT NOT NULL,
 currency CHAR(3) CHARACTER SET ascii NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_sandbox_payment_order (order_id),
 CONSTRAINT fk_sandbox_payment_order FOREIGN KEY (order_id) REFERENCES booking_orders(id),
 CONSTRAINT fk_sandbox_payment_buyer FOREIGN KEY (buyer_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
