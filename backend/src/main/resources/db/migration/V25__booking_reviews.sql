CREATE TABLE booking_reviews (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 order_id BIGINT NOT NULL,
 buyer_id BIGINT NOT NULL,
 creator_id BIGINT NOT NULL,
 rating INT NOT NULL,
 body VARCHAR(2000) NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_review_order (order_id),
 KEY idx_review_creator (creator_id,id),
 CONSTRAINT fk_review_order FOREIGN KEY (order_id) REFERENCES booking_orders(id),
 CONSTRAINT fk_review_buyer FOREIGN KEY (buyer_id) REFERENCES users(id),
 CONSTRAINT fk_review_creator FOREIGN KEY (creator_id) REFERENCES users(id),
 CONSTRAINT ck_review_rating CHECK (rating BETWEEN 1 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
