ALTER TABLE photography_quote_versions ADD COLUMN delivered_count INT NULL;
ALTER TABLE booking_orders
 MODIFY service_id BIGINT NULL,
 MODIFY service_version INT NULL,
 ADD COLUMN request_id BIGINT NULL,
 ADD COLUMN quote_id BIGINT NULL,
 ADD COLUMN quote_version INT NULL,
 ADD CONSTRAINT fk_booking_request FOREIGN KEY (request_id) REFERENCES photography_requests(id),
 ADD CONSTRAINT fk_booking_quote_version FOREIGN KEY (quote_id,quote_version) REFERENCES photography_quote_versions(quote_id,version),
 ADD UNIQUE KEY uk_booking_request (request_id),
 ADD CONSTRAINT ck_booking_origin CHECK ((service_id IS NOT NULL AND service_version IS NOT NULL AND request_id IS NULL AND quote_id IS NULL AND quote_version IS NULL) OR (service_id IS NULL AND service_version IS NULL AND request_id IS NOT NULL AND quote_id IS NOT NULL AND quote_version IS NOT NULL));
