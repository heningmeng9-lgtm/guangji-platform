CREATE TABLE login_rate_limits (
    bucket_key CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    window_start DATETIME(6) NOT NULL,
    attempts INT NOT NULL,
    PRIMARY KEY (bucket_key),
    KEY idx_login_rate_window (window_start)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
