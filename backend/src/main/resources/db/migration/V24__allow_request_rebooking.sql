-- A cancelled or expired order must not prevent a request from being booked again.
ALTER TABLE booking_orders DROP INDEX uk_booking_request, ADD INDEX idx_booking_request (request_id);
