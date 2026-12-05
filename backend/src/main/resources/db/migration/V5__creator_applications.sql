CREATE TABLE creator_applications (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    display_name VARCHAR(80) NOT NULL,
    introduction VARCHAR(1000) NOT NULL,
    portfolio_url VARCHAR(500) NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    review_reason VARCHAR(1000) NULL,
    reviewer_id BIGINT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    reviewed_at DATETIME(6) NULL,
    KEY idx_creator_user (user_id, id),
    KEY idx_creator_review (status, id),
    CONSTRAINT fk_creator_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_creator_reviewer FOREIGN KEY (reviewer_id) REFERENCES users(id),
    CONSTRAINT ck_creator_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
