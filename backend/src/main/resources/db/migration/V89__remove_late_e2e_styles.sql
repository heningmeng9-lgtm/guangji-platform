-- E2E records are test fixtures, not product content. Remove them completely;
-- favorites and revision records cascade with the style rows.
DELETE FROM photo_styles
WHERE LOWER(title) REGEXP '(^|[^a-z0-9])e2e([^a-z0-9]|$)';
