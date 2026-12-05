-- Dual-index operations. Java remains authoritative; each backend reports its own
-- status so a partial write can be retried without rewriting the successful side.
ALTER TABLE knowledge_entries
    ADD COLUMN vector_status VARCHAR(16) NOT NULL DEFAULT 'NOT_INDEXED',
    ADD COLUMN es_status VARCHAR(16) NOT NULL DEFAULT 'NOT_INDEXED',
    ADD COLUMN vector_error VARCHAR(500) NULL,
    ADD COLUMN es_error VARCHAR(500) NULL,
    ADD COLUMN content_hash CHAR(64) NULL,
    ADD COLUMN index_version INT NOT NULL DEFAULT 0;

ALTER TABLE knowledge_entries DROP CHECK ck_kb_index_status;
ALTER TABLE knowledge_entries
    ADD CONSTRAINT ck_kb_index_status CHECK (index_status IN ('NOT_INDEXED','PENDING','INDEXED','PARTIAL','FAILED'));

CREATE TABLE knowledge_index_control (
    id TINYINT NOT NULL PRIMARY KEY,
    paused TINYINT(1) NOT NULL DEFAULT 0,
    active_index_version INT NOT NULL DEFAULT 0,
    updated_by BIGINT NULL,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_kb_index_control_user FOREIGN KEY (updated_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO knowledge_index_control(id, paused, active_index_version) VALUES (1, 0, 0);

CREATE TABLE knowledge_index_generations (
    version INT NOT NULL PRIMARY KEY,
    status VARCHAR(16) NOT NULL DEFAULT 'BUILDING',
    total_entries INT NOT NULL DEFAULT 0,
    succeeded_entries INT NOT NULL DEFAULT 0,
    failed_entries INT NOT NULL DEFAULT 0,
    created_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    finished_at DATETIME(6) NULL,
    activated_at DATETIME(6) NULL,
    CONSTRAINT ck_kb_generation_status CHECK (status IN ('BUILDING','READY','ACTIVE','RETIRED','FAILED')),
    CONSTRAINT fk_kb_generation_user FOREIGN KEY (created_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE knowledge_index_jobs (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    entry_id BIGINT NOT NULL,
    entry_version INT NOT NULL,
    index_version INT NOT NULL DEFAULT 0,
    action VARCHAR(16) NOT NULL,
    targets VARCHAR(16) NOT NULL DEFAULT 'BOTH',
    status VARCHAR(16) NOT NULL DEFAULT 'QUEUED',
    attempts INT NOT NULL DEFAULT 0,
    vector_status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    es_status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    vector_error VARCHAR(500) NULL,
    es_error VARCHAR(500) NULL,
    segments INT NOT NULL DEFAULT 0,
    trace_id VARCHAR(64) NULL,
    requested_by BIGINT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    started_at DATETIME(6) NULL,
    finished_at DATETIME(6) NULL,
    KEY idx_kb_jobs_queue (status, id),
    KEY idx_kb_jobs_entry (entry_id, status),
    KEY idx_kb_jobs_generation (index_version, status),
    CONSTRAINT ck_kb_job_action CHECK (action IN ('INDEX','DELETE')),
    CONSTRAINT ck_kb_job_status CHECK (status IN ('QUEUED','RUNNING','SUCCEEDED','PARTIAL','FAILED','CANCELLED')),
    CONSTRAINT ck_kb_job_targets CHECK (targets IN ('BOTH','VECTOR','ES')),
    CONSTRAINT fk_kb_job_entry FOREIGN KEY (entry_id) REFERENCES knowledge_entries(id),
    CONSTRAINT fk_kb_job_user FOREIGN KEY (requested_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE ai_tasks
    ADD COLUMN trace_id VARCHAR(64) NULL,
    ADD COLUMN prompt_version VARCHAR(40) NULL,
    ADD COLUMN index_version INT NOT NULL DEFAULT 0,
    ADD COLUMN retrieval_status VARCHAR(24) NULL,
    ADD COLUMN retrieval_detail VARCHAR(2000) NULL,
    ADD COLUMN citation_status VARCHAR(16) NULL,
    ADD COLUMN contract_status VARCHAR(16) NULL;

CREATE TABLE ai_task_stage_events (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    task_id BIGINT NOT NULL,
    stage VARCHAR(24) NOT NULL,
    detail VARCHAR(1000) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    KEY idx_ai_stage_task (task_id, id),
    CONSTRAINT fk_ai_stage_task FOREIGN KEY (task_id) REFERENCES ai_tasks(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE ai_task_retrievals (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    task_id BIGINT NOT NULL,
    knowledge_id BIGINT NULL,
    knowledge_version INT NULL,
    title VARCHAR(200) NULL,
    rank_no INT NOT NULL,
    fusion_score DECIMAL(12,8) NULL,
    vector_rank INT NULL,
    es_rank INT NULL,
    rerank_score DECIMAL(12,8) NULL,
    degraded VARCHAR(120) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    KEY idx_ai_retrieval_task (task_id, rank_no),
    CONSTRAINT fk_ai_retrieval_task FOREIGN KEY (task_id) REFERENCES ai_tasks(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
