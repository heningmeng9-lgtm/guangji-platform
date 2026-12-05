ALTER TABLE photography_guides ADD COLUMN cover_file_id BIGINT NULL;
ALTER TABLE photography_guides ADD CONSTRAINT fk_guide_cover FOREIGN KEY (cover_file_id) REFERENCES stored_files(id);
