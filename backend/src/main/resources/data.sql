-- 种子数据：data.sql 每次启动都会执行，全部语句必须幂等（v2.0.0 起）
-- users 用 INSERT IGNORE：已存在的账号不覆盖，避免每次重启重置用户已修改的密码
INSERT IGNORE INTO users (username, password, email, nickname, role, status) VALUES
('admin', '$2a$10$dmhjCXPUTj7aMPIHhsGMbupKF/RrkDH3V3Tp/0Y1g0DxgFFzNa5ma', 'admin@example.com', '管理员', 1, 1),
('zhangwei', '$2a$10$dmhjCXPUTj7aMPIHhsGMbupKF/RrkDH3V3Tp/0Y1g0DxgFFzNa5ma', 'zhangwei@example.com', '张伟', 0, 1),
('lili', '$2a$10$dmhjCXPUTj7aMPIHhsGMbupKF/RrkDH3V3Tp/0Y1g0DxgFFzNa5ma', 'lili@example.com', '李丽', 0, 1);

INSERT IGNORE INTO categories (name, description, sort_order) VALUES
('校园生活', '记录校园里的点点滴滴', 1),
('学习心得', '分享学习经验和心得', 2),
('技术分享', '技术文章和编程技巧', 3),
('娱乐休闲', '娱乐八卦和休闲时光', 4),
('求职招聘', '求职信息和招聘资讯', 5);

-- articles 按 title 判重，避免每次重启重复插入
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '我的大学生活', '<p>大学生活是人生中最美好的时光之一...</p><p>在这里，我结识了很多好朋友，学到了很多知识...</p>', '记录我丰富多彩的大学生活', 1, 2, '/covers/campus.svg', 156, 23, 8, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '我的大学生活');

INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT 'Vue3学习笔记', '<p>Vue3带来了很多新特性，比如Composition API...</p><p>响应式系统也有很大改进...</p>', '分享Vue3的学习心得和体会', 3, 3, '/covers/vue.svg', 234, 45, 12, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = 'Vue3学习笔记');

INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT 'Java后端开发入门', '<p>Spring Boot是目前最流行的Java后端框架...</p><p>本文介绍如何快速搭建一个Spring Boot项目...</p>', 'Java后端开发的入门指南', 3, 2, '/covers/java.svg', 189, 34, 15, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = 'Java后端开发入门');

-- v2.2.3 封面本地化迁移：旧 AI 生图接口已失效，已入库种子文章改指本站自托管封面；
-- 按旧 URL 前缀+标题匹配、幂等，重复启动无副作用（用户自填外链不受影响）
UPDATE articles SET cover_image = '/covers/campus.svg' WHERE title = '我的大学生活' AND cover_image LIKE '%/text_to_image?%';
UPDATE articles SET cover_image = '/covers/vue.svg' WHERE title = 'Vue3学习笔记' AND cover_image LIKE '%/text_to_image?%';
UPDATE articles SET cover_image = '/covers/java.svg' WHERE title = 'Java后端开发入门' AND cover_image LIKE '%/text_to_image?%';
-- 其余仍指向失效生图接口的文章（非种子）清空封面，前端走渐变+首字兜底
UPDATE articles SET cover_image = NULL WHERE cover_image LIKE '%/text_to_image?%';
UPDATE users SET avatar = NULL WHERE avatar LIKE '%/text_to_image?%';

-- comments 按 (article_id, content) 判重
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT 1, 2, '写得真好！', 0, 1
WHERE NOT EXISTS (SELECT 1 FROM comments WHERE article_id = 1 AND content = '写得真好！');

INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT 1, 2, '同感，大学生活确实很美好', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM comments WHERE article_id = 1 AND content = '同感，大学生活确实很美好');

INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT 2, 2, '感谢分享，学到了很多', 0, 1
WHERE NOT EXISTS (SELECT 1 FROM comments WHERE article_id = 2 AND content = '感谢分享，学到了很多');

INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT 3, 2, '期待更多技术文章', 0, 1
WHERE NOT EXISTS (SELECT 1 FROM comments WHERE article_id = 3 AND content = '期待更多技术文章');

INSERT IGNORE INTO tags (name, color, status) VALUES
('校园', '#409EFF', 1),
('Vue', '#67C23A', 1),
('Java', '#E6A23C', 1),
('生活', '#F56C6C', 1),
('视频', '#9B59B6', 1),
('短视频', '#E74C3C', 1),
('校园日常', '#1ABC9C', 1),
('学习', '#3498DB', 1),
('科技', '#2C3E50', 1),
('美食', '#E67E22', 1),
('运动', '#27AE60', 1),
('音乐', '#8E44AD', 1);

INSERT IGNORE INTO article_tags (article_id, tag_id) VALUES
(1, 1), (1, 4), (2, 2), (3, 3);

INSERT IGNORE INTO follows (user_id, follow_id) VALUES
(2, 1), (3, 1), (3, 2);

-- v2.2.2 种子源迁移：Google 示例桶已不再公开（403），已入库的旧种子改指新源；
-- 按旧 url 精确匹配、幂等，重复启动无副作用（新库无旧行则为 no-op）
UPDATE videos SET url = 'https://archive.org/download/BigBuckBunny_124/Content/big_buck_bunny_720p_surround.mp4', embed_url = 'https://archive.org/download/BigBuckBunny_124/Content/big_buck_bunny_720p_surround.mp4' WHERE url = 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4';
UPDATE videos SET url = 'https://archive.org/download/ElephantsDream/ed_hd_512kb.mp4', embed_url = 'https://archive.org/download/ElephantsDream/ed_hd_512kb.mp4' WHERE url = 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4';
UPDATE videos SET url = 'https://archive.org/download/Sintel/sintel-2048-stereo_512kb.mp4', embed_url = 'https://archive.org/download/Sintel/sintel-2048-stereo_512kb.mp4' WHERE url = 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4';
UPDATE videos SET url = 'https://archive.org/download/tears_of_steel_720p/tears_of_steel_720p.mp4', embed_url = 'https://archive.org/download/tears_of_steel_720p/tears_of_steel_720p.mp4' WHERE url = 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4';
UPDATE videos SET url = 'https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4', embed_url = 'https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4', title = '短视频：花开时刻 Flower', description = 'MDN CC0 示例视频：花朵绽放特写，治愈系短片。', duration = '' WHERE url = 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4';
UPDATE videos SET url = 'https://media.w3.org/2010/05/bunny/trailer.mp4', embed_url = 'https://media.w3.org/2010/05/bunny/trailer.mp4', title = '短视频：大兔子邦尼预告片', description = 'W3C 示例视频：Blender 开放电影《大兔子邦尼》预告片。', duration = '' WHERE url = 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4';
UPDATE videos SET url = 'https://media.w3.org/2010/05/sintel/trailer.mp4', embed_url = 'https://media.w3.org/2010/05/sintel/trailer.mp4', title = '短视频：辛特尔预告片', description = 'W3C 示例视频：Blender 开放电影《辛特尔》预告片。', duration = '' WHERE url = 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4';
UPDATE videos SET url = 'https://test-videos.co.uk/vids/jellyfish/mp4/h264/720/Jellyfish_720_10s_1MB.mp4', embed_url = 'https://test-videos.co.uk/vids/jellyfish/mp4/h264/720/Jellyfish_720_10s_1MB.mp4', title = '短视频：水母 Jellyfish', description = '开放测试视频：水母游动的 10 秒高清片段。', duration = '00:10' WHERE url = 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoyrides.mp4';

-- ================= v2.0.0 示例视频（v2.2.2 换源） =================
-- 均为开放许可示例视频（Blender 开放电影经 archive.org 分发 / W3C / MDN CC0 示例），
-- url 唯一键 + INSERT IGNORE 保证幂等
INSERT IGNORE INTO videos (title, description, url, embed_url, source_type, cover_gradient, category_id, author_id, duration, is_short, view_count, like_count, favorite_count, comment_count, share_count, status) VALUES
('大兔子邦尼 Big Buck Bunny', 'Blender 基金会开放电影（CC-BY 许可）：一只大兔子在森林里与三只小动物斗智斗勇的搞笑动画短片。', 'https://archive.org/download/BigBuckBunny_124/Content/big_buck_bunny_720p_surround.mp4', 'https://archive.org/download/BigBuckBunny_124/Content/big_buck_bunny_720p_surround.mp4', 'mp4', 'linear-gradient(135deg, #667eea 0%, #764ba2 100%)', 4, 2, '09:56', 0, 328, 56, 12, 0, 3, 1),
('大象之梦 Elephants Dream', 'Blender 基金会第一部开放电影（CC-BY 许可）：超现实主义的机器世界之旅，适合影视动画课程赏析。', 'https://archive.org/download/ElephantsDream/ed_hd_512kb.mp4', 'https://archive.org/download/ElephantsDream/ed_hd_512kb.mp4', 'mp4', 'linear-gradient(135deg, #f093fb 0%, #f5576c 100%)', 4, 3, '10:53', 0, 214, 38, 9, 0, 2, 1),
('辛特尔 Sintel', 'Blender 基金会开放电影（CC-BY 许可）：少女辛特尔寻找小龙的奇幻冒险故事，画面精美。', 'https://archive.org/download/Sintel/sintel-2048-stereo_512kb.mp4', 'https://archive.org/download/Sintel/sintel-2048-stereo_512kb.mp4', 'mp4', 'linear-gradient(135deg, #4facfe 0%, #00f2fe 100%)', 4, 2, '14:48', 0, 456, 89, 21, 0, 5, 1),
('钢铁之泪 Tears of Steel', 'Blender 基金会开放电影（CC-BY 许可）：真人实拍与 CG 特效结合的科幻短片，阿姆斯特丹机器人入侵。', 'https://archive.org/download/tears_of_steel_720p/tears_of_steel_720p.mp4', 'https://archive.org/download/tears_of_steel_720p/tears_of_steel_720p.mp4', 'mp4', 'linear-gradient(135deg, #43e97b 0%, #38f9d7 100%)', 3, 1, '12:14', 0, 287, 47, 11, 0, 4, 1),
('短视频：花开时刻 Flower', 'MDN CC0 示例视频：花朵绽放特写，治愈系短片。', 'https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4', 'https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4', 'mp4', 'linear-gradient(135deg, #fa709a 0%, #fee140 100%)', 4, 3, '', 1, 512, 102, 18, 0, 7, 1),
('短视频：大兔子邦尼预告片', 'W3C 示例视频：Blender 开放电影《大兔子邦尼》预告片。', 'https://media.w3.org/2010/05/bunny/trailer.mp4', 'https://media.w3.org/2010/05/bunny/trailer.mp4', 'mp4', 'linear-gradient(135deg, #30cfd0 0%, #330867 100%)', 4, 2, '', 1, 398, 76, 14, 0, 6, 1),
('短视频：辛特尔预告片', 'W3C 示例视频：Blender 开放电影《辛特尔》预告片。', 'https://media.w3.org/2010/05/sintel/trailer.mp4', 'https://media.w3.org/2010/05/sintel/trailer.mp4', 'mp4', 'linear-gradient(135deg, #a8edea 0%, #fed6e3 100%)', 1, 3, '', 1, 623, 134, 25, 0, 9, 1),
('短视频：水母 Jellyfish', '开放测试视频：水母游动的 10 秒高清片段。', 'https://test-videos.co.uk/vids/jellyfish/mp4/h264/720/Jellyfish_720_10s_1MB.mp4', 'https://test-videos.co.uk/vids/jellyfish/mp4/h264/720/Jellyfish_720_10s_1MB.mp4', 'mp4', 'linear-gradient(135deg, #ff9a9e 0%, #fecfef 100%)', 1, 1, '00:10', 1, 341, 65, 10, 0, 4, 1);

-- video_tags 种子：按 url 查视频、按 name 查标签，不依赖自增 id；INSERT IGNORE 保证幂等
INSERT IGNORE INTO video_tags (video_id, tag_id)
SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('视频', '校园日常')
WHERE v.url = 'https://archive.org/download/BigBuckBunny_124/Content/big_buck_bunny_720p_surround.mp4';

INSERT IGNORE INTO video_tags (video_id, tag_id)
SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('视频', '科技')
WHERE v.url = 'https://archive.org/download/ElephantsDream/ed_hd_512kb.mp4';

INSERT IGNORE INTO video_tags (video_id, tag_id)
SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('视频', '音乐')
WHERE v.url = 'https://archive.org/download/Sintel/sintel-2048-stereo_512kb.mp4';

INSERT IGNORE INTO video_tags (video_id, tag_id)
SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('视频', '科技', '学习')
WHERE v.url = 'https://archive.org/download/tears_of_steel_720p/tears_of_steel_720p.mp4';

INSERT IGNORE INTO video_tags (video_id, tag_id)
SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('短视频', '运动')
WHERE v.url = 'https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4';

INSERT IGNORE INTO video_tags (video_id, tag_id)
SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('短视频', '校园日常')
WHERE v.url = 'https://media.w3.org/2010/05/bunny/trailer.mp4';

INSERT IGNORE INTO video_tags (video_id, tag_id)
SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('短视频', '美食', '校园日常')
WHERE v.url = 'https://media.w3.org/2010/05/sintel/trailer.mp4';

INSERT IGNORE INTO video_tags (video_id, tag_id)
SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('短视频', '运动', '音乐')
WHERE v.url = 'https://test-videos.co.uk/vids/jellyfish/mp4/h264/720/Jellyfish_720_10s_1MB.mp4';
