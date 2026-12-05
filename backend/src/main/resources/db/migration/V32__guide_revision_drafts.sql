CREATE TABLE guide_revision_drafts (
 guide_id BIGINT NOT NULL PRIMARY KEY,
 title VARCHAR(160) NOT NULL, category VARCHAR(40) NOT NULL,
 description VARCHAR(1000) NOT NULL, body MEDIUMTEXT NOT NULL,
 price_minor BIGINT NOT NULL, copyright_notice VARCHAR(500) NOT NULL,
 license_terms VARCHAR(1000) NOT NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'DRAFT', review_reason VARCHAR(1000) NULL,
 updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 CONSTRAINT fk_revision_guide FOREIGN KEY (guide_id) REFERENCES photography_guides(id),
 CONSTRAINT ck_revision_status CHECK (status IN ('DRAFT','PENDING_REVIEW','REJECTED')),
 CONSTRAINT ck_revision_price CHECK (price_minor >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
