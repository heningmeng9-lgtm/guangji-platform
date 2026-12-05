-- 公开拍法库只保留有独立封面、明确标题和已审核说明的正式内容。
-- 不以测试、样例或演示记录充数；缺少正式封面的历史记录退出公开库，仍可由管理员补全后重新发布。

UPDATE photo_styles
SET cover_url = CASE title
  WHEN '公园林荫道并肩漫步' THEN '/images/curated-styles/park-walk-v2.png'
  WHEN '草地坐姿看向远处' THEN '/images/curated-styles/park-lawn-seated-v2.png'
  WHEN '街角橱窗回眸' THEN '/images/curated-styles/street-window-turn-v2.png'
  WHEN '路口等待绿灯' THEN '/images/curated-styles/crosswalk-wait-v2.png'
  WHEN '窗边侧脸阅读' THEN '/images/curated-styles/cafe-profile-reading-v2.png'
  WHEN '咖啡桌上的对坐互动' THEN '/images/curated-styles/cafe-pastry-interaction-v2.png'
  WHEN '树影下的半身肖像' THEN '/images/curated-styles/tree-shade-portrait-v2.png'
  WHEN '傍晚逆光牵手前行' THEN '/images/curated-styles/sunset-couple-v2.png'
  WHEN '湖边栏杆停步交谈' THEN '/images/curated-styles/lake-rail-talk-v2.png'
  WHEN '草地回头整理衣角' THEN '/images/curated-styles/lawn-turn-hem-v2.png'
  WHEN '窗边翻页停顿' THEN '/images/curated-styles/cafe-page-turn-v2.png'
  WHEN '递杯后的轻声回应' THEN '/images/curated-styles/cafe-cup-response-v2.png'
  ELSE cover_url
END,
status = 'PUBLISHED'
WHERE title IN ('公园林荫道并肩漫步','草地坐姿看向远处','街角橱窗回眸','路口等待绿灯','窗边侧脸阅读','咖啡桌上的对坐互动','树影下的半身肖像','傍晚逆光牵手前行','湖边栏杆停步交谈','草地回头整理衣角','窗边翻页停顿','递杯后的轻声回应');

-- 任何没有封面或名称明显属于测试/演示的历史记录都不再对用户公开。
UPDATE photo_styles
SET status = 'ARCHIVED'
WHERE status = 'PUBLISHED'
  AND title NOT IN ('公园林荫道并肩漫步','草地坐姿看向远处','街角橱窗回眸','路口等待绿灯','窗边侧脸阅读','咖啡桌上的对坐互动','树影下的半身肖像','傍晚逆光牵手前行','湖边栏杆停步交谈','草地回头整理衣角','窗边翻页停顿','递杯后的轻声回应')
  AND (cover_url IS NULL OR TRIM(cover_url) = '' OR LOWER(title) REGEXP 'demo|test|sample|演示|测试|示例|样例');

-- 让公开卡片显示实际管理员账号，而不是虚构发布者。
INSERT INTO content_audit_logs (content_type, content_id, action, actor_id, detail)
SELECT 'STYLE', s.id, 'STATUS_CHANGED', u.id, 'PUBLISHED'
FROM photo_styles s
JOIN users u ON u.id = (SELECT id FROM users WHERE role = 'ADMIN' AND status = 'ACTIVE' ORDER BY id LIMIT 1)
WHERE s.status = 'PUBLISHED'
  AND s.title IN ('公园林荫道并肩漫步','草地坐姿看向远处','街角橱窗回眸','路口等待绿灯','窗边侧脸阅读','咖啡桌上的对坐互动','树影下的半身肖像','傍晚逆光牵手前行','湖边栏杆停步交谈','草地回头整理衣角','窗边翻页停顿','递杯后的轻声回应')
  AND NOT EXISTS (
    SELECT 1 FROM content_audit_logs l
    WHERE l.content_type = 'STYLE' AND l.content_id = s.id
      AND l.action = 'STATUS_CHANGED' AND l.detail = 'PUBLISHED'
  );
