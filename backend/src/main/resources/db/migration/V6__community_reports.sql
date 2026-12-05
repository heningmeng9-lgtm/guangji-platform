CREATE TABLE community_reports (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 post_id BIGINT NOT NULL,
 reporter_id BIGINT NOT NULL,
 reason VARCHAR(1000) NOT NULL,
 status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
 resolution VARCHAR(1000) NULL,
 reviewer_id BIGINT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 resolved_at DATETIME(6) NULL,
 KEY idx_reports_status (status,id),
 CONSTRAINT fk_report_post FOREIGN KEY (post_id) REFERENCES posts(id),
 CONSTRAINT fk_report_user FOREIGN KEY (reporter_id) REFERENCES users(id),
 CONSTRAINT fk_report_reviewer FOREIGN KEY (reviewer_id) REFERENCES users(id),
 CONSTRAINT ck_report_status CHECK (status IN ('PENDING','RESOLVED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
