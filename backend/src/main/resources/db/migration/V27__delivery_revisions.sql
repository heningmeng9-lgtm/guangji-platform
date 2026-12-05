CREATE TABLE delivery_revisions (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 order_id BIGINT NOT NULL,
 buyer_id BIGINT NOT NULL,
 idempotency_key VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 description VARCHAR(2000) NOT NULL,
 status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 completed_at DATETIME(6) NULL,
 UNIQUE KEY uk_delivery_revision_key (order_id,idempotency_key),
 KEY idx_delivery_revision_order (order_id,id),
 CONSTRAINT fk_delivery_revision_order FOREIGN KEY (order_id) REFERENCES booking_orders(id),
 CONSTRAINT fk_delivery_revision_buyer FOREIGN KEY (buyer_id) REFERENCES users(id),
 CONSTRAINT ck_delivery_revision_status CHECK (status IN ('PENDING','COMPLETED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE delivery_files ADD COLUMN revision_id BIGINT NULL,
 ADD COLUMN published BOOLEAN NOT NULL DEFAULT FALSE,
 ADD CONSTRAINT fk_delivery_file_revision FOREIGN KEY (revision_id) REFERENCES delivery_revisions(id),
 ADD KEY idx_delivery_file_revision (order_id,revision_id,stage);

UPDATE delivery_files d JOIN booking_orders o ON o.id=d.order_id
 SET d.published=TRUE
 WHERE (d.stage='PREVIEW' AND o.status IN ('PREVIEW_DELIVERY','FINAL_DELIVERY','COMPLETED','REFUNDED'))
    OR (d.stage='FINAL' AND o.status IN ('FINAL_DELIVERY','COMPLETED','REFUNDED'));
