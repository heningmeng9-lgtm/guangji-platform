ALTER TABLE knowledge_entries ADD COLUMN indexed_at DATETIME(6) NULL;
ALTER TABLE knowledge_entries ADD COLUMN index_error VARCHAR(500) NULL;
