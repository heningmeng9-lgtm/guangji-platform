ALTER TABLE photographer_profiles ADD COLUMN cover_file_id BIGINT NULL AFTER cover_url;
ALTER TABLE photographer_profiles ADD CONSTRAINT fk_photographer_cover_file FOREIGN KEY (cover_file_id) REFERENCES stored_files(id);
