-- 摄影知识库基础管理：管理员维护的免费公开知识条目。
-- 每条记录来源、作者、许可与版本；索引/切分状态由后端维护。
-- 真实 Milvus 入库、向量检索与分段切分联调后置，不得伪造已完成状态。
CREATE TABLE knowledge_entries (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 title VARCHAR(120) NOT NULL,
 category VARCHAR(40) NOT NULL,
 summary VARCHAR(500) NULL,
 content MEDIUMTEXT NOT NULL,
 source_name VARCHAR(120) NULL,
 source_url VARCHAR(500) NULL,
 author VARCHAR(120) NULL,
 license_note VARCHAR(80) NOT NULL DEFAULT '未声明',
 version INT NOT NULL DEFAULT 1,
 status VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
 index_status VARCHAR(24) NOT NULL DEFAULT 'NOT_INDEXED',
 segment_count INT NOT NULL DEFAULT 0,
 published_at DATETIME(6) NULL,
 created_by BIGINT NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 KEY idx_kb_public (status,published_at,id),
 CONSTRAINT fk_kb_creator FOREIGN KEY (created_by) REFERENCES users(id),
 CONSTRAINT ck_kb_status CHECK (status IN ('DRAFT','PUBLISHED','ARCHIVED')),
 CONSTRAINT ck_kb_index_status CHECK (index_status IN ('NOT_INDEXED','PENDING','INDEXED','FAILED')),
 CONSTRAINT ck_kb_version CHECK (version >= 1),
 CONSTRAINT ck_kb_segments CHECK (segment_count >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;