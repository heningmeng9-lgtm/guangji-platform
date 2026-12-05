ALTER TABLE request_reference_images
 ADD COLUMN source_file_id BIGINT NULL AFTER file_id,
 ADD UNIQUE KEY uk_request_reference_source (request_id, source_file_id),
 ADD CONSTRAINT fk_request_reference_source FOREIGN KEY (source_file_id) REFERENCES stored_files(id);
