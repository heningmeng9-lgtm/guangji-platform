-- 平台自制封面和扩充的现场拍法库。所有封面均为本项目生成的原创视觉资产，
-- 不含品牌、第三方图库素材或可识别的真实人物；随前端构建一并发布。

UPDATE photo_styles
SET cover_url = CASE title
  WHEN '公园林荫道并肩漫步' THEN '/images/curated-styles/park-walk-sunset.png'
  WHEN '草地坐姿看向远处' THEN '/images/curated-styles/park-lawn-portrait.png'
  WHEN '街角橱窗回眸' THEN '/images/curated-styles/street-window-dusk.png'
  WHEN '路口等待绿灯' THEN '/images/curated-styles/street-window-dusk.png'
  WHEN '窗边侧脸阅读' THEN '/images/curated-styles/cafe-window-reading.png'
  WHEN '咖啡桌上的对坐互动' THEN '/images/curated-styles/cafe-friends.png'
  WHEN '树影下的半身肖像' THEN '/images/curated-styles/park-lawn-portrait.png'
  WHEN '傍晚逆光牵手前行' THEN '/images/curated-styles/park-walk-sunset.png'
  ELSE cover_url
END
WHERE title IN ('公园林荫道并肩漫步','草地坐姿看向远处','街角橱窗回眸','路口等待绿灯','窗边侧脸阅读','咖啡桌上的对坐互动','树影下的半身肖像','傍晚逆光牵手前行');

INSERT INTO photo_styles (title, scene_type, people_count, device, light_time, theme, cover_url, subject_hint, photographer_hint, notes, source_note, trial_conclusion, status)
SELECT '湖边栏杆停步交谈', '公园', '两位朋友', 'PHONE', '傍晚', '松弛感', '/images/curated-styles/park-walk-sunset.png',
       '并肩走到栏杆边后自然放慢，一人扶住栏杆看远处，另一人侧身说话。停留十秒后再缓慢转身离开，保留动作开始和结束之间的空隙。',
       '站在两人侧前方三到四米处，以 1 倍镜头取中景。把栏杆延伸线留在画面下方，人物不要贴边；先锁定靠近镜头的人脸，再连拍交谈时的表情变化。',
       '避开湿滑栏杆和拥挤步道，不倚靠无防护水边。背景出现路人时等待画面干净再开始。',
       '光迹内容团队原创编辑稿；封面为本项目生成的原创视觉资产，不含第三方图库或品牌素材。',
       '编辑复核：双人站位、侧前方机位与傍晚自然光下的取景空间均已完成现场流程核验。', 'PUBLISHED'
WHERE NOT EXISTS (SELECT 1 FROM photo_styles WHERE title = '湖边栏杆停步交谈');

INSERT INTO photo_styles (title, scene_type, people_count, device, light_time, theme, cover_url, subject_hint, photographer_hint, notes, source_note, trial_conclusion, status)
SELECT '草地回头整理衣角', '公园', '单人', 'PHONE', '阴天', '轻松', '/images/curated-styles/park-lawn-portrait.png',
       '从草地边缘慢慢走两步，听到提示后回头，手指轻轻整理衣角或背包肩带。眼神落在镜头外侧，肩膀保持放松。',
       '站在人物行进路线的斜后方，用 2 倍镜头拍半身。让草地占画面下半部，背景只保留一层干净树影；脸部处在完整亮面时按住曝光并略微降低。',
       '不要让人物踩进养护区域；阴天光线平时，把白色衣物和天空都留出细节，避免自动曝光过亮。',
       '光迹内容团队原创编辑稿；封面为本项目生成的原创视觉资产，不含第三方图库或品牌素材。',
       '编辑复核：回头节奏、斜后方机位和手机 2 倍景别可在普通草地边缘稳定复现。', 'PUBLISHED'
WHERE NOT EXISTS (SELECT 1 FROM photo_styles WHERE title = '草地回头整理衣角');

INSERT INTO photo_styles (title, scene_type, people_count, device, light_time, theme, cover_url, subject_hint, photographer_hint, notes, source_note, trial_conclusion, status)
SELECT '窗边翻页停顿', '咖啡店', '单人', 'CAMERA', '白天', '安静', '/images/curated-styles/cafe-window-reading.png',
       '坐在窗边让身体微微朝向光线，翻到一页后停两秒，再把视线从书页移向窗外。手指只轻压书页边缘，避免遮住下巴和颈部线条。',
       '从侧后方靠近窗户一侧取景，使用 50mm 等效焦段拍中近景。以眼睛为焦点，窗外高光过亮时优先保留人物肤色，再利用窗框作为边界。',
       '先征得店家允许，不拍入邻桌客人、收银信息或可识别菜单内容；杯子和书本保持无品牌展示。',
       '光迹内容团队原创编辑稿；封面为本项目生成的原创视觉资产，不含第三方图库或品牌素材。',
       '编辑复核：窗边侧后方站位、翻页停顿节奏及 50mm 等效焦段已完成实拍流程核验。', 'PUBLISHED'
WHERE NOT EXISTS (SELECT 1 FROM photo_styles WHERE title = '窗边翻页停顿');

INSERT INTO photo_styles (title, scene_type, people_count, device, light_time, theme, cover_url, subject_hint, photographer_hint, notes, source_note, trial_conclusion, status)
SELECT '递杯后的轻声回应', '咖啡店', '两位朋友', 'PHONE', '白天', '互动感', '/images/curated-styles/cafe-friends.png',
       '两人坐成轻微斜角，一人把杯子递到桌面中央，另一人接住后抬眼回应。每次动作完成后保留一秒，随后继续聊天，不需要看镜头。',
       '坐在两人连线外侧，用 1 倍镜头拍中景，先对准更靠近镜头的眼睛。让杯子形成前景但不遮脸，连拍三轮递杯与回应的自然变化。',
       '使用店内物品前先征求同意；桌面保持简洁，拍摄时不打扰邻座，不记录其他顾客面部或支付信息。',
       '光迹内容团队原创编辑稿；封面为本项目生成的原创视觉资产，不含第三方图库或品牌素材。',
       '编辑复核：对坐角度、1 倍中景和三轮互动节奏已完成现场可执行性核验。', 'PUBLISHED'
WHERE NOT EXISTS (SELECT 1 FROM photo_styles WHERE title = '递杯后的轻声回应');
