-- E2E 是自动化验收数据，不能作为用户可浏览的拍法内容。
-- 正式库由 V77/V80 的管理员审核内容和各自独立封面提供。
UPDATE photo_styles
SET status = 'ARCHIVED'
WHERE status = 'PUBLISHED'
  AND LOWER(title) REGEXP '(^|[^a-z0-9])e2e([^a-z0-9]|$)';
