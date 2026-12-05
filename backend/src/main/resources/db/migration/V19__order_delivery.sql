ALTER TABLE booking_orders DROP CHECK ck_booking_status;
ALTER TABLE booking_orders ADD CONSTRAINT ck_booking_status CHECK (status IN ('PENDING_PAYMENT','BOOKED','SERVICE_IN_PROGRESS','PREVIEW_DELIVERY','FINAL_DELIVERY','COMPLETED','CANCELLED','EXPIRED'));

CREATE TABLE delivery_files (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 order_id BIGINT NOT NULL,
 file_id BIGINT NOT NULL,
 uploader_id BIGINT NOT NULL,
 stage VARCHAR(16) NOT NULL,
 idempotency_key VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 content_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_delivery_file (file_id),
 UNIQUE KEY uk_delivery_key (order_id,idempotency_key),
 KEY idx_delivery_order (order_id,stage,id),
 CONSTRAINT fk_delivery_order FOREIGN KEY (order_id) REFERENCES booking_orders(id),
 CONSTRAINT fk_delivery_file FOREIGN KEY (file_id) REFERENCES stored_files(id),
 CONSTRAINT fk_delivery_uploader FOREIGN KEY (uploader_id) REFERENCES users(id),
 CONSTRAINT ck_delivery_stage CHECK (stage IN ('PREVIEW','FINAL'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE delivery_selections (
 order_id BIGINT NOT NULL PRIMARY KEY,
 buyer_id BIGINT NOT NULL,
 notes VARCHAR(2000) NOT NULL DEFAULT '',
 confirmed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 CONSTRAINT fk_selection_order FOREIGN KEY (order_id) REFERENCES booking_orders(id),
 CONSTRAINT fk_selection_buyer FOREIGN KEY (buyer_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE delivery_selection_items (
 order_id BIGINT NOT NULL,
 delivery_file_id BIGINT NOT NULL,
 PRIMARY KEY(order_id,delivery_file_id),
 CONSTRAINT fk_selection_items_selection FOREIGN KEY (order_id) REFERENCES delivery_selections(order_id),
 CONSTRAINT fk_selection_items_file FOREIGN KEY (delivery_file_id) REFERENCES delivery_files(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
