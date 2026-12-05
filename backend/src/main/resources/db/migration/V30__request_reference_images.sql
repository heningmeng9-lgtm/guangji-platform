-- 拍摄需求参考图：仅需求拥有者可上传/移除，访问需服务端授权（拥有者、需求开放期间的创作者、已承接订单的摄影师）。
CREATE TABLE request_reference_images (
 request_id BIGINT NOT NULL,
 file_id BIGINT NOT NULL,
 position_index INT NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY (request_id, file_id),
 UNIQUE KEY uk_request_ref_position (request_id, position_index),
 CONSTRAINT fk_request_ref_request FOREIGN KEY (request_id) REFERENCES photography_requests(id),
 CONSTRAINT fk_request_ref_file FOREIGN KEY (file_id) REFERENCES stored_files(id),
 CONSTRAINT ck_request_ref_position CHECK (position_index >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;