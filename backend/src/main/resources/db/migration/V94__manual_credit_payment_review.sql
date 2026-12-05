ALTER TABLE credit_orders
  DROP CHECK ck_credit_order_status,
  MODIFY status VARCHAR(24) NOT NULL,
  ADD COLUMN payment_reference VARCHAR(120) NULL AFTER status,
  ADD COLUMN buyer_note VARCHAR(500) NULL AFTER payment_reference,
  ADD COLUMN reviewed_by BIGINT NULL AFTER paid_at,
  ADD COLUMN reviewed_at DATETIME(6) NULL AFTER reviewed_by,
  ADD COLUMN review_note VARCHAR(500) NULL AFTER reviewed_at,
  ADD KEY idx_credit_orders_review (status,created_at),
  ADD CONSTRAINT ck_credit_order_status CHECK (status IN ('PENDING_PAYMENT','PENDING_REVIEW','PAID','CANCELLED','EXPIRED','REFUNDED')),
  ADD CONSTRAINT fk_credit_order_reviewer FOREIGN KEY (reviewed_by) REFERENCES users(id);
