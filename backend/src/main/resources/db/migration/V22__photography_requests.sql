CREATE TABLE photography_requests (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 buyer_id BIGINT NOT NULL,
 title VARCHAR(160) NOT NULL,
 shoot_type VARCHAR(80) NOT NULL,
 location_description VARCHAR(200) NOT NULL,
 desired_at DATETIME(6) NOT NULL,
 budget_minor BIGINT NOT NULL,
 people_count INT NOT NULL,
 style VARCHAR(200) NOT NULL,
 requirements VARCHAR(2000) NOT NULL,
 status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 published_at DATETIME(6) NULL,
 KEY idx_request_buyer (buyer_id,id), KEY idx_request_public (status,id),
 CONSTRAINT fk_request_buyer FOREIGN KEY (buyer_id) REFERENCES users(id),
 CONSTRAINT ck_request_status CHECK (status IN ('DRAFT','OPEN','CLOSED','MATCHED')),
 CONSTRAINT ck_request_budget CHECK (budget_minor >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE photography_quotes (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 request_id BIGINT NOT NULL,
 creator_id BIGINT NOT NULL,
 current_version INT NOT NULL,
 status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_quote_creator_request (request_id,creator_id),
 CONSTRAINT fk_quote_request FOREIGN KEY (request_id) REFERENCES photography_requests(id),
 CONSTRAINT fk_quote_creator FOREIGN KEY (creator_id) REFERENCES users(id),
 CONSTRAINT ck_quote_status CHECK (status IN ('ACTIVE','WITHDRAWN','ACCEPTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE photography_quote_versions (
 quote_id BIGINT NOT NULL,
 version INT NOT NULL,
 price_minor BIGINT NOT NULL,
 description VARCHAR(2000) NOT NULL,
 delivery_terms VARCHAR(2000) NOT NULL,
 availability_id BIGINT NOT NULL,
 expires_at DATETIME(6) NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY (quote_id,version),
 CONSTRAINT fk_quote_version_quote FOREIGN KEY (quote_id) REFERENCES photography_quotes(id),
 CONSTRAINT fk_quote_version_slot FOREIGN KEY (availability_id) REFERENCES photographer_availability(id),
 CONSTRAINT ck_quote_price CHECK (price_minor >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
