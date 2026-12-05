ALTER TABLE personal_photo_method_versions ADD COLUMN reference_source VARCHAR(64) NULL;

CREATE TABLE plan_reference_images (
 owner_id BIGINT NOT NULL,
 source_key VARCHAR(64) NOT NULL,
 plan_no INT NOT NULL,
 content_hash VARCHAR(64) NOT NULL,
 task_id BIGINT NULL,
 storage_key VARCHAR(255) NULL,
 mime_type VARCHAR(40) NULL,
 PRIMARY KEY (owner_id,source_key,plan_no,content_hash),
 UNIQUE KEY uk_plan_reference_task (task_id),
 FOREIGN KEY (task_id) REFERENCES ai_tasks(id),
 FOREIGN KEY (owner_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO plan_reference_images(owner_id,source_key,plan_no,content_hash,task_id,storage_key,mime_type)
SELECT m.owner_id,CONCAT('M',r.method_id,'V',r.version),1,'',r.task_id,r.storage_key,r.mime_type
FROM personal_method_reference_images r JOIN personal_photo_methods m ON m.id=r.method_id;
