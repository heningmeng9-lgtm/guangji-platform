ALTER TABLE credit_orders ADD COLUMN refunded_at DATETIME(6) NULL AFTER paid_at;

CREATE TABLE credit_sandbox_refunds (
    order_id BIGINT NOT NULL PRIMARY KEY,
    buyer_id BIGINT NOT NULL,
    amount_minor BIGINT NOT NULL,
    currency CHAR(3) CHARACTER SET ascii NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_credit_refund_order FOREIGN KEY (order_id) REFERENCES credit_orders(id),
    CONSTRAINT fk_credit_refund_buyer FOREIGN KEY (buyer_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
