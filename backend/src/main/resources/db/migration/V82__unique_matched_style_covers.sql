-- 每条拍法使用独立、与场景和动作一一对应的原创封面，避免重复人物和错误的场景暗示。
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
END
WHERE title IN ('公园林荫道并肩漫步','草地坐姿看向远处','街角橱窗回眸','路口等待绿灯','窗边侧脸阅读','咖啡桌上的对坐互动','树影下的半身肖像','傍晚逆光牵手前行','湖边栏杆停步交谈','草地回头整理衣角','窗边翻页停顿','递杯后的轻声回应');
