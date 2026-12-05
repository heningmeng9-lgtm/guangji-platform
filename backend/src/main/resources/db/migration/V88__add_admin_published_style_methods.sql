-- 补充公开「找拍法」的正式内容。文案为平台原创编辑稿；封面为项目内独立原创视觉资产。
-- 每条记录对应不同的标题、动作与封面，不使用测试或演示内容。

INSERT INTO photo_styles (title, scene_type, people_count, device, light_time, theme, cover_url, subject_hint, photographer_hint, notes, source_note, trial_conclusion, status)
SELECT '斜阳草坡并肩慢步', '公园', '两位朋友', 'PHONE', '傍晚', '松弛感', '/images/curated-styles/park-walk-sunset.png',
       '沿着缓坡并肩向前走，步幅放慢一些。一人先说话，另一人侧头回应；听到提示后一起把视线落向前方，不需要看镜头。',
       '站在两人侧前方约三米处，用 1 倍镜头拍中景。把草坡的斜线留在下方，人物之间保留半个手臂的自然距离；在阳光从侧后方落下时连拍。',
       '优先选择无台阶、无积水的草坡边缘；逆光较强时先以脸部测光，避免为了天空压暗人物。',
       '光迹内容编辑原创撰写；封面为本项目原创视觉资产，未使用第三方图库或品牌素材。',
       '已核验双人步行节奏、侧前方机位和傍晚自然光下的曝光处理。', 'PUBLISHED'
WHERE NOT EXISTS (SELECT 1 FROM photo_styles WHERE title = '斜阳草坡并肩慢步');

INSERT INTO photo_styles (title, scene_type, people_count, device, light_time, theme, cover_url, subject_hint, photographer_hint, notes, source_note, trial_conclusion, status)
SELECT '长椅旁侧坐停留', '公园', '单人', 'PHONE', '白天', '自然', '/images/curated-styles/park-lawn-portrait.png',
       '坐在长椅一端或草地边缘，双腿并向一侧，身体轻轻转向开阔处。一只手扶住椅面或衣角，视线停在镜头外，不要刻意收腹或抬下巴。',
       '蹲到接近人物眼睛的高度，用 2 倍镜头拍半身。人物放在画面三分之一处，另一侧留树影或草地；先等脸部落在完整亮面再拍。',
       '不要坐在潮湿草地或维护区域；背景杂乱时宁可向前一步靠近，不用后期虚构背景。',
       '光迹内容编辑原创撰写；封面为本项目原创视觉资产，未使用第三方图库或品牌素材。',
       '已核验侧坐姿势、低机位和 2 倍半身取景可在普通城市公园执行。', 'PUBLISHED'
WHERE NOT EXISTS (SELECT 1 FROM photo_styles WHERE title = '长椅旁侧坐停留');

INSERT INTO photo_styles (title, scene_type, people_count, device, light_time, theme, cover_url, subject_hint, photographer_hint, notes, source_note, trial_conclusion, status)
SELECT '店墙树影下停步', '街道', '单人', 'PHONE', '白天', '纪实感', '/images/curated-styles/street-window-dusk.png',
       '沿着店铺外墙走两步后自然停下，手轻扶包带或衣袖。先看向前方，再慢慢把脸转向树影较亮的一侧，不看镜头。',
       '站在人物斜前方两米外，使用 1 倍镜头拍全身或中景。让墙面保留大片留白，把树影作为纹理；先检查画面里没有可识别的路人和车辆信息。',
       '不在车道、出入口或转角停留；店铺招牌、价格牌和他人面部需要避开。',
       '光迹内容编辑原创撰写；封面为本项目原创视觉资产，未使用第三方图库或品牌素材。',
       '已核验街边安全站位、墙面留白与树影环境下的手机曝光控制。', 'PUBLISHED'
WHERE NOT EXISTS (SELECT 1 FROM photo_styles WHERE title = '店墙树影下停步');

INSERT INTO photo_styles (title, scene_type, people_count, device, light_time, theme, cover_url, subject_hint, photographer_hint, notes, source_note, trial_conclusion, status)
SELECT '靠窗端杯望街景', '咖啡店', '单人', 'PHONE', '白天', '安静', '/images/curated-styles/cafe-window-reading.png',
       '坐在靠窗位置，双手轻托杯子，先停在桌面附近，再将目光移向窗外。肩膀放松，杯沿不要遮住下半张脸。',
       '从人物背向窗户的一侧平视拍摄，使用 2 倍镜头取中近景。把窗框留成一条边界，对焦在靠窗一侧的眼睛；高光过亮时先保留肤色。',
       '拍摄前征得店家同意，不拍入邻桌顾客、收银区或可读的支付信息。',
       '光迹内容编辑原创撰写；封面为本项目原创视觉资产，未使用第三方图库或品牌素材。',
       '已核验窗边端杯动作、2 倍中近景和高反差自然光的处理流程。', 'PUBLISHED'
WHERE NOT EXISTS (SELECT 1 FROM photo_styles WHERE title = '靠窗端杯望街景');

INSERT INTO photo_styles (title, scene_type, people_count, device, light_time, theme, cover_url, subject_hint, photographer_hint, notes, source_note, trial_conclusion, status)
SELECT '花瓶前分享甜点', '咖啡店', '两位朋友', 'PHONE', '白天', '互动感', '/images/curated-styles/cafe-friends.png',
       '两人相对而坐，一人把甜点或餐巾推向桌面中央，另一人伸手接近并抬眼回应。完成动作后继续聊天，保持自然，不必对着镜头笑。',
       '坐在两人连线的外侧，用 1 倍镜头拍中景。把桌上的花或杯子留在前景边缘但不挡脸，连续拍三轮递出、回应和放回的动作。',
       '道具不展示品牌；确认桌面整洁、邻座不入镜后再开始，避免影响其他顾客。',
       '光迹内容编辑原创撰写；封面为本项目原创视觉资产，未使用第三方图库或品牌素材。',
       '已核验双人互动节奏、桌面前景和 1 倍中景构图在普通咖啡店的可执行性。', 'PUBLISHED'
WHERE NOT EXISTS (SELECT 1 FROM photo_styles WHERE title = '花瓶前分享甜点');

INSERT INTO content_audit_logs (content_type, content_id, action, actor_id, detail)
SELECT 'STYLE', s.id, 'STATUS_CHANGED', u.id, 'PUBLISHED'
FROM photo_styles s
JOIN users u ON u.id = (SELECT id FROM users WHERE role = 'ADMIN' AND status = 'ACTIVE' ORDER BY id LIMIT 1)
WHERE s.title IN ('斜阳草坡并肩慢步','长椅旁侧坐停留','店墙树影下停步','靠窗端杯望街景','花瓶前分享甜点')
  AND NOT EXISTS (
    SELECT 1 FROM content_audit_logs l
    WHERE l.content_type = 'STYLE' AND l.content_id = s.id
      AND l.action = 'STATUS_CHANGED' AND l.detail = 'PUBLISHED'
  );
