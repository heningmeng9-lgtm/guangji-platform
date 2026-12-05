CREATE TABLE booking_messages (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 order_id BIGINT NOT NULL,
 sender_id BIGINT NOT NULL,
 idempotency_key VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 body VARCHAR(2000) NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_booking_message_key (order_id,sender_id,idempotency_key),
 KEY idx_booking_message_order (order_id,id),
 CONSTRAINT fk_booking_message_order FOREIGN KEY (order_id) REFERENCES booking_orders(id),
 CONSTRAINT fk_booking_message_sender FOREIGN KEY (sender_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
