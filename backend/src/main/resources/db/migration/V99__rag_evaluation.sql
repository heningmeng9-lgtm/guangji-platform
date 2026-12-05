-- Retrieval evaluation set and reports. Cases store expected keywords rather than
-- precomputed hits, so Recall@K/MRR are measured against real retrieval responses.
CREATE TABLE rag_eval_sets (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(500) NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    created_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT ck_rag_eval_set_status CHECK (status IN ('ACTIVE','ARCHIVED')),
    CONSTRAINT fk_rag_eval_set_user FOREIGN KEY (created_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE rag_eval_cases (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    set_id BIGINT NOT NULL,
    question VARCHAR(1000) NOT NULL,
    expected_keywords VARCHAR(1000) NOT NULL,
    no_answer TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    KEY idx_rag_eval_case_set (set_id, id),
    CONSTRAINT fk_rag_eval_case_set FOREIGN KEY (set_id) REFERENCES rag_eval_sets(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE rag_eval_runs (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    set_id BIGINT NOT NULL,
    index_version INT NOT NULL DEFAULT 0,
    status VARCHAR(16) NOT NULL DEFAULT 'RUNNING',
    k_value INT NOT NULL DEFAULT 5,
    case_count INT NOT NULL DEFAULT 0,
    recall_at_k DECIMAL(6,4) NULL,
    mrr DECIMAL(6,4) NULL,
    no_answer_rate DECIMAL(6,4) NULL,
    citation_valid_rate DECIMAL(6,4) NULL,
    degraded_count INT NOT NULL DEFAULT 0,
    avg_latency_ms INT NULL,
    note VARCHAR(500) NULL,
    created_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    finished_at DATETIME(6) NULL,
    CONSTRAINT ck_rag_eval_run_status CHECK (status IN ('RUNNING','SUCCEEDED','PARTIAL','FAILED')),
    CONSTRAINT fk_rag_eval_run_set FOREIGN KEY (set_id) REFERENCES rag_eval_sets(id),
    CONSTRAINT fk_rag_eval_run_user FOREIGN KEY (created_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE rag_eval_results (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    run_id BIGINT NOT NULL,
    case_id BIGINT NOT NULL,
    retrieved_documents VARCHAR(1000) NULL,
    hit TINYINT(1) NOT NULL DEFAULT 0,
    reciprocal_rank DECIMAL(8,6) NOT NULL DEFAULT 0,
    no_answer_handled TINYINT(1) NULL,
    latency_ms INT NULL,
    degraded VARCHAR(160) NULL,
    error VARCHAR(300) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    KEY idx_rag_eval_result_run (run_id, id),
    CONSTRAINT fk_rag_eval_result_run FOREIGN KEY (run_id) REFERENCES rag_eval_runs(id) ON DELETE CASCADE,
    CONSTRAINT fk_rag_eval_result_case FOREIGN KEY (case_id) REFERENCES rag_eval_cases(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
