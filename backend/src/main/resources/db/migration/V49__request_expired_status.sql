ALTER TABLE photography_requests DROP CHECK ck_request_status;
ALTER TABLE photography_requests ADD CONSTRAINT ck_request_status CHECK (status IN ('DRAFT','OPEN','MATCHED','CLOSED','EXPIRED'));

UPDATE photography_requests
SET status='EXPIRED'
WHERE status='OPEN' AND desired_at<=UTC_TIMESTAMP(6);
