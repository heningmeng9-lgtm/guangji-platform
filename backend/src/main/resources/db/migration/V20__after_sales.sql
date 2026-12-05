ALTER TABLE booking_orders DROP CHECK ck_booking_status;
ALTER TABLE booking_orders ADD CONSTRAINT ck_booking_status CHECK (status IN ('PENDING_PAYMENT','BOOKED','SERVICE_IN_PROGRESS','PREVIEW_DELIVERY','FINAL_DELIVERY','COMPLETED','CANCELLED','EXPIRED','REFUNDED'));

CREATE TABLE after_sales (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 applicant_id BIGINT NOT NULL,
 order_type VARCHAR(16) NOT NULL,
 order_id BIGINT NOT NULL,
 idempotency_key VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 reason VARCHAR(2000) NOT NULL,
 status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
 review_reason VARCHAR(1000) NULL,
 reviewer_id BIGINT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 reviewed_at DATETIME(6) NULL,
 UNIQUE KEY uk_after_sale_key (applicant_id,idempotency_key),
 KEY idx_after_sale_order (order_type,order_id,status),
 KEY idx_after_sale_status (status,id),
 CONSTRAINT fk_after_sale_applicant FOREIGN KEY (applicant_id) REFERENCES users(id),
 CONSTRAINT fk_after_sale_reviewer FOREIGN KEY (reviewer_id) REFERENCES users(id),
 CONSTRAINT ck_after_sale_type CHECK (order_type IN ('BOOKING','GUIDE')),
 CONSTRAINT ck_after_sale_status CHECK (status IN ('PENDING','APPROVED','REJECTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE sandbox_refunds (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 after_sale_id BIGINT NOT NULL,
 order_type VARCHAR(16) NOT NULL,
 order_id BIGINT NOT NULL,
 amount_minor BIGINT NOT NULL,
 currency CHAR(3) CHARACTER SET ascii NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_refund_case (after_sale_id),
 UNIQUE KEY uk_refund_order (order_type,order_id),
 CONSTRAINT fk_refund_case FOREIGN KEY (after_sale_id) REFERENCES after_sales(id),
 CONSTRAINT ck_refund_amount CHECK (amount_minor >= 0),
 CONSTRAINT ck_refund_type CHECK (order_type IN ('BOOKING','GUIDE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
