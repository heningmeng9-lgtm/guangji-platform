-- 找拍法的首批正式内容库。内容为平台原创编辑稿，不依赖前端演示卡片。
-- 不写入封面图，避免把无授权图库图片混入正式内容；运营可后续在素材台账补充已授权封面。

INSERT INTO photo_styles (title, scene_type, people_count, device, light_time, theme, cover_url, subject_hint, photographer_hint, notes, source_note, trial_conclusion, status)
SELECT '公园林荫道并肩漫步', '公园', '两位朋友', 'PHONE', '傍晚', '自然', NULL,
       '两人并肩向前走，不必看镜头。每走五六步互相说一句当天的小事，听到对方回应后再自然转头。手臂保持放松，步幅比平时略小。',
       '站在两人侧前方约两米处，用 1 倍镜头跟随。将路线边缘或树影放进画面形成引导线，先锁定较亮一侧脸部并略降曝光，连续拍摄行走与回头的衔接。',
       '避开正午顶光和人流密集背景；逆光时优先保住脸部曝光。不要边倒退边看屏幕，先确认身后路线安全。',
       '光迹内容团队原创编辑稿：基于手机自然光人像的通用现场操作整理。',
       '首批内容核验：按双人步行节奏、侧前方机位与 1 倍镜头的可执行性完成编辑复核。', 'PUBLISHED'
WHERE NOT EXISTS (SELECT 1 FROM photo_styles WHERE title = '公园林荫道并肩漫步');

INSERT INTO photo_styles (title, scene_type, people_count, device, light_time, theme, cover_url, subject_hint, photographer_hint, notes, source_note, trial_conclusion, status)
SELECT '草地坐姿看向远处', '公园', '单人', 'PHONE', '白天', '自然', NULL,
       '坐在干净草地边缘，双腿朝一侧收拢，一只手自然撑在身后，另一只手轻碰衣角或草叶。视线看向镜头外侧，不要刻意抬下巴。',
       '蹲到与人物眼睛接近的高度，使用 2 倍镜头或靠近后裁切。让人物位于画面一侧，另一侧留给草地或树影；点按脸部后将曝光轻微下调。',
       '避免从站立高度俯拍造成头大身小；草地潮湿或有虫时更换为长椅边缘同样执行。',
       '光迹内容团队原创编辑稿：基于手机人像机位与自然光控制的通用现场操作整理。',
       '首批内容核验：姿势、低机位和景别组合已完成编辑复核，适用于普通公园草地。', 'PUBLISHED'
WHERE NOT EXISTS (SELECT 1 FROM photo_styles WHERE title = '草地坐姿看向远处');

INSERT INTO photo_styles (title, scene_type, people_count, device, light_time, theme, cover_url, subject_hint, photographer_hint, notes, source_note, trial_conclusion, status)
SELECT '街角橱窗回眸', '街道', '单人', 'PHONE', '傍晚', '散步感', NULL,
       '沿着橱窗缓慢走三步，在第三步时回头看向身后，不看镜头。手里可拿饮料或书，避免双手垂直贴在身体两侧。',
       '站在人物行进方向的侧后方，用 2 倍镜头拍半身。让橱窗反射或店招灯光成为背景层次，拍摄前确认玻璃里没有无关路人和敏感信息。',
       '在公共道路拍摄时不阻挡通行；避免将商家价格牌、他人面部或车牌拍入主体画面。',
       '光迹内容团队原创编辑稿：基于城市街拍中行走与回眸动作的通用现场操作整理。',
       '首批内容核验：动作时序、侧后方取景和街道隐私避坑已完成编辑复核。', 'PUBLISHED'
WHERE NOT EXISTS (SELECT 1 FROM photo_styles WHERE title = '街角橱窗回眸');

INSERT INTO photo_styles (title, scene_type, people_count, device, light_time, theme, cover_url, subject_hint, photographer_hint, notes, source_note, trial_conclusion, status)
SELECT '路口等待绿灯', '街道', '单人', 'PHONE', '阴天', '自然', NULL,
       '站在安全等候区，身体微侧，重心放在后脚，低头看一下手里的物品或望向街对面。绿灯前后各停留两三秒，动作保持缓慢。',
       '摄影者站在同侧人行道，使用 1 倍或 2 倍镜头平视拍摄。利用斑马线、路沿或建筑立面形成线条，但不进入车行道，也不要求人物停在危险位置。',
       '安全优先：不在路中央、转角盲区或正在通行时摆拍；拍摄结束立即离开等候区。',
       '光迹内容团队原创编辑稿：基于城市公共空间安全拍摄的通用现场操作整理。',
       '首批内容核验：安全边界、站位和画面线条的使用原则已完成编辑复核。', 'PUBLISHED'
WHERE NOT EXISTS (SELECT 1 FROM photo_styles WHERE title = '路口等待绿灯');

INSERT INTO photo_styles (title, scene_type, people_count, device, light_time, theme, cover_url, subject_hint, photographer_hint, notes, source_note, trial_conclusion, status)
SELECT '窗边侧脸阅读', '咖啡店', '单人', 'PHONE', '白天', '自然', NULL,
       '坐在靠窗位置，身体向窗户转四十五度，双手翻书或轻扶杯子。视线停在书页或窗外，让肩膀自然下沉。',
       '从人物背向窗户的一侧拍摄，保持镜头与脸部平齐。优先使用 2 倍镜头，背景留少量窗框；点按脸部后稍降曝光，保留窗外高光。',
       '先征得店家允许，不占用通道和邻座；不要拍到其他顾客正脸或支付信息。',
       '光迹内容团队原创编辑稿：基于窗边自然光肖像的通用现场操作整理。',
       '首批内容核验：侧身角度、2 倍景别与高光控制步骤已完成编辑复核。', 'PUBLISHED'
WHERE NOT EXISTS (SELECT 1 FROM photo_styles WHERE title = '窗边侧脸阅读');

INSERT INTO photo_styles (title, scene_type, people_count, device, light_time, theme, cover_url, subject_hint, photographer_hint, notes, source_note, trial_conclusion, status)
SELECT '咖啡桌上的对坐互动', '咖啡店', '两位朋友', 'PHONE', '白天', '散步感', NULL,
       '两人斜向而坐，不必同时看镜头。一人递出杯子或甜点，另一人接住并抬眼回应；动作放慢，给摄影者连续拍三次的时间。',
       '坐在两人连线的侧前方，用 1 倍镜头拍中景。前景可留一只虚化杯子，焦点放在更靠近镜头的脸；窗边反差大时以脸部曝光为准。',
       '道具只做互动，不遮挡脸；拍摄前确认桌面和背景没有顾客隐私信息。',
       '光迹内容团队原创编辑稿：基于朋友对坐互动与室内自然光的通用现场操作整理。',
       '首批内容核验：互动节奏、侧前方构图和前景使用方式已完成编辑复核。', 'PUBLISHED'
WHERE NOT EXISTS (SELECT 1 FROM photo_styles WHERE title = '咖啡桌上的对坐互动');

INSERT INTO photo_styles (title, scene_type, people_count, device, light_time, theme, cover_url, subject_hint, photographer_hint, notes, source_note, trial_conclusion, status)
SELECT '树影下的半身肖像', '公园', '单人', 'CAMERA', '阴天', '自然', NULL,
       '站在树荫边缘，让脸部朝向开阔天空。双手一高一低处理衣角、包带或头发，保持下巴略微向前而非仰起。',
       '使用 50mm 等效焦段拍半身，机位与眼睛齐平。先观察脸上是否有零碎斑驳光，若有则向完整阴影或完整亮处移动，避免明暗切过眼睛。',
       '阴天也要注意背景亮度，人物靠近明亮背景时可增加少量曝光补偿；不提供固定参数，以现场测光为准。',
       '光迹内容团队原创编辑稿：基于人像光线完整性与中焦段构图的通用现场操作整理。',
       '首批内容核验：树影中避开碎光、平视半身和背景亮度判断已完成编辑复核。', 'PUBLISHED'
WHERE NOT EXISTS (SELECT 1 FROM photo_styles WHERE title = '树影下的半身肖像');

INSERT INTO photo_styles (title, scene_type, people_count, device, light_time, theme, cover_url, subject_hint, photographer_hint, notes, source_note, trial_conclusion, status)
SELECT '傍晚逆光牵手前行', '公园', '情侣', 'PHONE', '傍晚', '情侣', NULL,
       '两人牵手朝光线方向缓慢前行，其中一人稍微领先半步。不要看镜头，走到光线穿过头发的位置时自然互看或停下。',
       '让太阳位于人物侧后方，不要正对镜头。使用 1 倍镜头拍全身或中景，先对人物脸部测光，必要时轻微提高曝光；连续拍摄以保留发丝边缘光。',
       '阳光刺眼时改为侧逆光并让人物轻微转脸；避免把太阳完全压在头顶造成强烈眩光。',
       '光迹内容团队原创编辑稿：基于傍晚逆光双人行走的通用现场操作整理。',
       '首批内容核验：侧逆光方向、步行距离和手机曝光调整原则已完成编辑复核。', 'PUBLISHED'
WHERE NOT EXISTS (SELECT 1 FROM photo_styles WHERE title = '傍晚逆光牵手前行');
