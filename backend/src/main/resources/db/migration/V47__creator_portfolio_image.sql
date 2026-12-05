ALTER TABLE creator_applications ADD COLUMN portfolio_file_id BIGINT NULL AFTER portfolio_url;
ALTER TABLE creator_applications ADD CONSTRAINT fk_creator_portfolio_file FOREIGN KEY (portfolio_file_id) REFERENCES stored_files(id);
