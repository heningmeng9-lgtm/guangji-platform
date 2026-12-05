CREATE TABLE photography_services (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 creator_id BIGINT NOT NULL,
 current_version INT NOT NULL,
 status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 KEY idx_service_creator (creator_id,id),
 CONSTRAINT fk_service_creator FOREIGN KEY (creator_id) REFERENCES users(id),
 CONSTRAINT ck_service_status CHECK (status IN ('DRAFT','ACTIVE','INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE photography_service_versions (
 service_id BIGINT NOT NULL,
 version INT NOT NULL,
 title VARCHAR(160) NOT NULL,
 description VARCHAR(2000) NOT NULL,
 price_minor BIGINT NOT NULL,
 duration_minutes INT NOT NULL,
 location_description VARCHAR(200) NOT NULL,
 delivered_count INT NOT NULL,
 delivery_days INT NOT NULL,
 revision_count INT NOT NULL,
 cancellation_terms VARCHAR(2000) NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY (service_id,version),
 CONSTRAINT fk_service_version_service FOREIGN KEY (service_id) REFERENCES photography_services(id),
 CONSTRAINT ck_service_price CHECK (price_minor >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE photographer_availability (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 creator_id BIGINT NOT NULL,
 starts_at DATETIME(6) NOT NULL,
 ends_at DATETIME(6) NOT NULL,
 status VARCHAR(16) NOT NULL DEFAULT 'AVAILABLE',
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 KEY idx_availability_owner (creator_id,starts_at,ends_at),
 CONSTRAINT fk_availability_creator FOREIGN KEY (creator_id) REFERENCES users(id),
 CONSTRAINT ck_availability_status CHECK (status IN ('AVAILABLE','HELD','BOOKED','CANCELLED')),
 CONSTRAINT ck_availability_time CHECK (ends_at > starts_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
