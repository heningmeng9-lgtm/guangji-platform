CREATE TABLE app_releases (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    version_name VARCHAR(40) NOT NULL,
    version_code INT NOT NULL,
    platform VARCHAR(16) NOT NULL DEFAULT 'ANDROID',
    file_name VARCHAR(180) NOT NULL,
    storage_key VARCHAR(180) NOT NULL,
    size_bytes BIGINT NOT NULL,
    sha256 CHAR(64) NOT NULL,
    changelog VARCHAR(2000) NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
    published_at DATETIME(6) NULL,
    created_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_app_release_version (platform, version_code),
    CONSTRAINT ck_app_release_status CHECK (status IN ('DRAFT','PUBLISHED','RETIRED')),
    CONSTRAINT fk_app_release_user FOREIGN KEY (created_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
