-- 管理端内容素材台账：来源、授权证据及内容参考图关联。
CREATE TABLE admin_content_assets (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 target_type VARCHAR(16) NOT NULL,
 target_id BIGINT NOT NULL,
 asset_role VARCHAR(16) NOT NULL,
 asset_url VARCHAR(1000) NOT NULL,
 source_name VARCHAR(160) NOT NULL,
 source_url VARCHAR(1000) NULL,
 license_type VARCHAR(80) NOT NULL,
 license_proof_url VARCHAR(1000) NULL,
 notes VARCHAR(1000) NULL,
 created_by BIGINT NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 CONSTRAINT ck_admin_asset_target CHECK (target_type IN ('STYLE','KNOWLEDGE')),
 CONSTRAINT ck_admin_asset_role CHECK (asset_role IN ('COVER','REFERENCE','EVIDENCE')),
 CONSTRAINT fk_admin_asset_creator FOREIGN KEY (created_by) REFERENCES users(id),
 KEY idx_admin_assets_target(target_type,target_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
