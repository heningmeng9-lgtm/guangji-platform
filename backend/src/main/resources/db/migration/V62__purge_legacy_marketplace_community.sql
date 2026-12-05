-- Legacy marketplace/community data is deliberately purged only after the
-- complete database-and-uploads snapshot made immediately before this migration.
-- Queue physical objects before removing their bookkeeping rows.
INSERT IGNORE INTO image_deletion_queue(storage_key)
 SELECT storage_key FROM stored_files WHERE purpose IN ('POST_IMAGE','REQUEST_REFERENCE','GUIDE_COVER','ORDER_DELIVERY','PHOTOGRAPHER_COVER','CREATOR_PORTFOLIO');

DROP TABLE IF EXISTS sandbox_refunds;
DROP TABLE IF EXISTS after_sales;
DROP TABLE IF EXISTS settlement_events;
DROP TABLE IF EXISTS settlement_entries;
DROP TABLE IF EXISTS delivery_selection_items;
DROP TABLE IF EXISTS delivery_selections;
DROP TABLE IF EXISTS delivery_files;
DROP TABLE IF EXISTS delivery_revisions;
DROP TABLE IF EXISTS booking_messages;
DROP TABLE IF EXISTS booking_reviews;
DROP TABLE IF EXISTS sandbox_payments;
DROP TABLE IF EXISTS booking_orders;
DROP TABLE IF EXISTS photography_quote_versions;
DROP TABLE IF EXISTS photography_quotes;
DROP TABLE IF EXISTS request_reference_images;
DROP TABLE IF EXISTS photography_requests;
DROP TABLE IF EXISTS photography_service_versions;
DROP TABLE IF EXISTS photography_services;
DROP TABLE IF EXISTS photographer_availability;
DROP TABLE IF EXISTS creator_applications;
DROP TABLE IF EXISTS photographer_profiles;
DROP TABLE IF EXISTS guide_revision_drafts;
DROP TABLE IF EXISTS guide_entitlements;
DROP TABLE IF EXISTS guide_sandbox_payments;
DROP TABLE IF EXISTS guide_orders;
DROP TABLE IF EXISTS guide_versions;
DROP TABLE IF EXISTS photography_guides;
DROP TABLE IF EXISTS credit_sandbox_refunds;
DROP TABLE IF EXISTS credit_sandbox_payments;
DROP TABLE IF EXISTS credit_orders;
DROP TABLE IF EXISTS credit_packages;
DROP TABLE IF EXISTS community_reports;
DROP TABLE IF EXISTS comments;
DROP TABLE IF EXISTS post_favorites;
DROP TABLE IF EXISTS post_likes;
DROP TABLE IF EXISTS post_tags;
DROP TABLE IF EXISTS post_images;
DROP TABLE IF EXISTS posts;
DROP TABLE IF EXISTS user_follows;
DROP TABLE IF EXISTS shooting_plan_steps;
DROP TABLE IF EXISTS shooting_plans;

DELETE FROM stored_files WHERE purpose IN ('POST_IMAGE','REQUEST_REFERENCE','GUIDE_COVER','ORDER_DELIVERY','PHOTOGRAPHER_COVER','CREATOR_PORTFOLIO');
ALTER TABLE ai_tasks DROP INDEX uk_ai_tasks_applied_request, DROP COLUMN applied_request_id;
