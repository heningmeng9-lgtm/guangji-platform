ALTER TABLE photographer_profiles
  ADD COLUMN review_status VARCHAR(20) NOT NULL DEFAULT 'PENDING_REVIEW' AFTER visible,
  ADD COLUMN review_reason VARCHAR(1000) NULL AFTER review_status,
  ADD COLUMN reviewer_id BIGINT NULL AFTER review_reason,
  ADD COLUMN reviewed_at DATETIME(6) NULL AFTER reviewer_id,
  ADD CONSTRAINT fk_photographer_profile_reviewer FOREIGN KEY (reviewer_id) REFERENCES users(id);

ALTER TABLE photography_services
  ADD COLUMN review_status VARCHAR(20) NOT NULL DEFAULT 'DRAFT' AFTER status,
  ADD COLUMN review_reason VARCHAR(1000) NULL AFTER review_status,
  ADD COLUMN reviewer_id BIGINT NULL AFTER review_reason,
  ADD COLUMN reviewed_at DATETIME(6) NULL AFTER reviewer_id,
  ADD CONSTRAINT fk_photography_service_reviewer FOREIGN KEY (reviewer_id) REFERENCES users(id);

UPDATE photographer_profiles SET review_status='APPROVED' WHERE visible=TRUE;
UPDATE photography_services SET review_status='APPROVED' WHERE status='ACTIVE';

CREATE INDEX idx_photographer_profile_review ON photographer_profiles(review_status,user_id);
CREATE INDEX idx_photography_service_review ON photography_services(review_status,id);
