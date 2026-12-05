ALTER TABLE users ADD COLUMN focal_lengths VARCHAR(80) NULL COMMENT '常用焦段偏好，逗号分隔如 24,77,120';
ALTER TABLE users ADD COLUMN shooting_balance TINYINT NULL COMMENT '出镜与掌镜倾向 0-100，NULL 表示未设置';