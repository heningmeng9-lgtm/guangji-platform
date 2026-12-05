-- The public catalogue contains only curator-approved cards.  Give every
-- remaining card its own scene-matched cover, then attribute publication to
-- the highest available role (ADMIN).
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
  WHEN '斜阳草坡并肩慢步' THEN '/images/curated-styles/park-walk-sunset.png'
  WHEN '长椅旁侧坐停留' THEN '/images/curated-styles/park-lawn-portrait.png'
  WHEN '店墙树影下停步' THEN '/images/curated-styles/street-window-dusk.png'
  WHEN '靠窗端杯望街景' THEN '/images/curated-styles/cafe-window-reading.png'
  WHEN '花瓶前分享甜点' THEN '/images/curated-styles/cafe-friends.png'
  ELSE cover_url
END,
status = 'PUBLISHED'
WHERE title IN (
  '公园林荫道并肩漫步','草地坐姿看向远处','街角橱窗回眸','路口等待绿灯',
  '窗边侧脸阅读','咖啡桌上的对坐互动','树影下的半身肖像','傍晚逆光牵手前行',
  '湖边栏杆停步交谈','草地回头整理衣角','窗边翻页停顿','递杯后的轻声回应',
  '斜阳草坡并肩慢步','长椅旁侧坐停留','店墙树影下停步','靠窗端杯望街景','花瓶前分享甜点'
);

INSERT INTO content_audit_logs (content_type, content_id, action, actor_id, detail)
SELECT 'STYLE', s.id, 'STATUS_CHANGED', admin.id, 'PUBLISHED'
FROM photo_styles s
JOIN users admin ON admin.id = (
  SELECT id FROM users WHERE role = 'ADMIN' AND status = 'ACTIVE' ORDER BY id LIMIT 1
)
WHERE s.status = 'PUBLISHED'
  AND s.title NOT REGEXP '(^|[^a-zA-Z0-9])E2E([^a-zA-Z0-9]|$)'
  AND NOT EXISTS (
    SELECT 1 FROM content_audit_logs l
    WHERE l.content_type = 'STYLE' AND l.content_id = s.id
      AND l.action = 'STATUS_CHANGED' AND l.detail = 'PUBLISHED'
  );
