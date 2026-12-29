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
SELECT '我的大学生活', '<p>大学生活是人生中最美好的时光之一...</p><p>在这里，我结识了很多好朋友，学到了很多知识...</p>', '记录我丰富多彩的大学生活', 1, 2, '/covers/articles/campus-life.jpg', 156, 23, 8, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '我的大学生活');

INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT 'Vue3学习笔记', '<p>Vue3带来了很多新特性，比如Composition API...</p><p>响应式系统也有很大改进...</p>', '分享Vue3的学习心得和体会', 3, 3, '/covers/articles/vue3-notes.jpg', 234, 45, 12, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = 'Vue3学习笔记');

INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT 'Java后端开发入门', '<p>Spring Boot是目前最流行的Java后端框架...</p><p>本文介绍如何快速搭建一个Spring Boot项目...</p>', 'Java后端开发的入门指南', 3, 2, '/covers/articles/java-backend.jpg', 189, 34, 15, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = 'Java后端开发入门');

-- v2.2.3 封面本地化迁移：旧 AI 生图接口已失效，已入库种子文章改指本站自托管封面；
-- 按旧 URL 前缀+标题匹配、幂等，重复启动无副作用（用户自填外链不受影响）
UPDATE articles SET cover_image = '/covers/articles/campus-life.jpg' WHERE title = '我的大学生活' AND cover_image LIKE '%/text_to_image?%';
UPDATE articles SET cover_image = '/covers/articles/vue3-notes.jpg' WHERE title = 'Vue3学习笔记' AND cover_image LIKE '%/text_to_image?%';
UPDATE articles SET cover_image = '/covers/articles/java-backend.jpg' WHERE title = 'Java后端开发入门' AND cover_image LIKE '%/text_to_image?%';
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

-- ================= 丰富种子数据（文章/评论/标签/关注/视频，全部幂等） =================
-- 早期重复种子去重：仅针对三个种子标题，保留最小 id，重复行的评论/标签/点赞/收藏
-- 先转移到保留行，通知与行为事件的 article 引用同步改指，最后删除重复行。
-- 无重复时全部为 no-op；限定 title IN 三种子标题，绝不触碰用户文章。
UPDATE comments c JOIN articles dup ON c.article_id = dup.id JOIN (SELECT title, MIN(id) AS keep_id FROM articles WHERE title IN ('我的大学生活', 'Vue3学习笔记', 'Java后端开发入门') GROUP BY title) k ON k.title = dup.title AND dup.id <> k.keep_id SET c.article_id = k.keep_id;
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT k.keep_id, at.tag_id FROM article_tags at JOIN articles dup ON at.article_id = dup.id JOIN (SELECT title, MIN(id) AS keep_id FROM articles WHERE title IN ('我的大学生活', 'Vue3学习笔记', 'Java后端开发入门') GROUP BY title) k ON k.title = dup.title AND dup.id <> k.keep_id;
INSERT IGNORE INTO article_likes (user_id, article_id) SELECT al.user_id, k.keep_id FROM article_likes al JOIN articles dup ON al.article_id = dup.id JOIN (SELECT title, MIN(id) AS keep_id FROM articles WHERE title IN ('我的大学生活', 'Vue3学习笔记', 'Java后端开发入门') GROUP BY title) k ON k.title = dup.title AND dup.id <> k.keep_id;
INSERT IGNORE INTO article_favorites (user_id, article_id) SELECT af.user_id, k.keep_id FROM article_favorites af JOIN articles dup ON af.article_id = dup.id JOIN (SELECT title, MIN(id) AS keep_id FROM articles WHERE title IN ('我的大学生活', 'Vue3学习笔记', 'Java后端开发入门') GROUP BY title) k ON k.title = dup.title AND dup.id <> k.keep_id;
UPDATE notifications n JOIN articles dup ON n.target_type = 'article' AND n.target_id = dup.id JOIN (SELECT title, MIN(id) AS keep_id FROM articles WHERE title IN ('我的大学生活', 'Vue3学习笔记', 'Java后端开发入门') GROUP BY title) k ON k.title = dup.title AND dup.id <> k.keep_id SET n.target_id = k.keep_id;
UPDATE behavior_events b JOIN articles dup ON b.target_type = 'article' AND b.target_id = dup.id JOIN (SELECT title, MIN(id) AS keep_id FROM articles WHERE title IN ('我的大学生活', 'Vue3学习笔记', 'Java后端开发入门') GROUP BY title) k ON k.title = dup.title AND dup.id <> k.keep_id SET b.target_id = k.keep_id;
DELETE dup FROM articles dup JOIN (SELECT title, MIN(id) AS keep_id FROM articles WHERE title IN ('我的大学生活', 'Vue3学习笔记', 'Java后端开发入门') GROUP BY title) k ON k.title = dup.title AND dup.id <> k.keep_id;

-- 新增种子用户（INSERT IGNORE 幂等）
INSERT IGNORE INTO users (username, password, email, nickname, role, status) VALUES
('wangqiang', '$2a$10$dmhjCXPUTj7aMPIHhsGMbupKF/RrkDH3V3Tp/0Y1g0DxgFFzNa5ma', 'wangqiang@example.com', '王强', 0, 1),
('chenjing', '$2a$10$dmhjCXPUTj7aMPIHhsGMbupKF/RrkDH3V3Tp/0Y1g0DxgFFzNa5ma', 'chenjing@example.com', '陈静', 0, 1),
('liuyang', '$2a$10$dmhjCXPUTj7aMPIHhsGMbupKF/RrkDH3V3Tp/0Y1g0DxgFFzNa5ma', 'liuyang@example.com', '刘洋', 0, 1),
('zhaomin', '$2a$10$dmhjCXPUTj7aMPIHhsGMbupKF/RrkDH3V3Tp/0Y1g0DxgFFzNa5ma', 'zhaomin@example.com', '赵敏', 0, 1),
('sunlei', '$2a$10$dmhjCXPUTj7aMPIHhsGMbupKF/RrkDH3V3Tp/0Y1g0DxgFFzNa5ma', 'sunlei@example.com', '孙磊', 0, 1),
('wuhao', '$2a$10$dmhjCXPUTj7aMPIHhsGMbupKF/RrkDH3V3Tp/0Y1g0DxgFFzNa5ma', 'wuhao@example.com', '吴昊', 0, 1);

-- 新增标签（INSERT IGNORE 按 name 唯一键幂等）
INSERT IGNORE INTO tags (name, color, status) VALUES
('考研', '#E74C3C', 1),
('宿舍', '#F39C12', 1),
('社团', '#16A085', 1),
('实习', '#2980B9', 1),
('面试', '#8E44AD', 1),
('摄影', '#D35400', 1),
('旅行', '#27AE60', 1),
('读书', '#7D6608', 1),
('编程', '#2E4053', 1),
('前端', '#1ABC9C', 1),
('后端', '#6C3483', 1),
('数据库', '#935116', 1),
('电影', '#922B21', 1);

-- 新增种子文章：按 title 判重，category_id/author_id 按名称子查询，不写死自增 id
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '宿舍改造记：把四人间住出幸福感', '<p>刚搬进宿舍那会儿，四个人的行李堆满了过道，桌面上全是快递盒和没拆封的教材。住了两个月之后我们实在忍不了，约好一个周末彻底改造，预算每人五十块，目标是让宿舍能下脚、能学习、还能接待客人。</p><p>第一步是断舍离。每人清出一个收纳箱放换季衣物，床底统一用带轮子的扁箱，鞋子全部上墙挂鞋架。桌面只留电脑、台灯和水杯，其余东西进抽屉分类盒。光是这一步，过道就宽敞了一倍，扫地机器人都能顺利通过了。</p><p>第二步是氛围。阳台挂了串暖光小灯，墙上贴了我们四个人去海边玩的照片墙，公共区域放了一张小地毯和两个懒人沙发。晚上关掉大灯开小灯，宿舍立刻有了咖啡馆的感觉，复习周在这里背书都比去图书馆排队舒服。</p><p>最后定了一张值日表贴在门后，垃圾每天轮流带下楼，公共物品谁用完谁补。改造完已经三个月了，宿舍没有反弹成原来的样子。我的体会是，宿舍幸福感不靠花钱，靠的是每个人都愿意维护共同的空间。</p>', '花了两百块和一个周末，我们宿舍从杂物间变成了全楼参观对象。', (SELECT id FROM categories WHERE name = '校园生活'), (SELECT id FROM users WHERE username = 'chenjing'), '/covers/articles/dorm-makeover.jpg', 486, 72, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '宿舍改造记：把四人间住出幸福感');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '食堂窗口测评：这五家我能连吃一个月', '<p>大一刚入学时我对食堂的印象只有便宜和管饱，吃了两年之后才发现，窗口和窗口之间的差距比想象中大得多。这学期我专门做了个测评表，每家至少吃三次，记录价格、分量和排队时间，最后选出五家能连吃一个月的。</p><p>一食堂的黄焖鸡是性价比之王，十三块钱鸡肉给得实在，汤汁拌饭能多吃半碗，缺点是饭点排队要十分钟，建议错峰。二食堂的麻辣香锅可以自选荤素，称重计价对胃口小的人很友好，微辣就已经很香了，不用挑战特辣。</p><p>三食堂的兰州拉面师傅是真功夫，面条现拉，牛肉汤底熬得很清亮，加一份凉拌牛肉才十八块。清真窗口的烤包子每天限量，下午四点出炉，去晚了就没了。最后是教工食堂对外开放的自助，十五块随便吃，蔬菜种类全校最多。</p><p>小建议：食堂的隐藏吃法是窗口混搭，比如买一份白切鸡配隔壁的炒青菜，再去免费汤窗口打碗紫菜蛋花汤。吃得满足又不超预算，一个月伙食费能控制在九百以内。大家有私藏窗口欢迎在评论区补充。</p>', '吃遍三个食堂四十多个窗口后，整理出这份不踩雷清单。', (SELECT id FROM categories WHERE name = '校园生活'), (SELECT id FROM users WHERE username = 'wangqiang'), '/covers/articles/canteen-review.jpg', 923, 141, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '食堂窗口测评：这五家我能连吃一个月');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '加入社团一年后，我收获了什么', '<p>大一开学时我一口气报了四个社团，街舞社面试直接被刷，摄影协会让我等通知，最后只进了学生会宣传部和一个读书会。当时觉得挺挫败，现在回头看，被刷掉的经历反而让我想清楚了自己到底想投入什么。</p><p>宣传部的工作听起来光鲜，实际上是做海报、写推文、活动现场扛相机。第一次独立负责迎新晚会的宣传，我把时间表排错了，差点让节目单开天窗。学姐没有骂我，而是陪我连夜重排流程，从那以后我做任何事都会先列清单再动手。</p><p>读书会是另一种收获。每两周共读一本书，轮流做分享，逼着我把看过的东西讲出来。以前我读书只划线，现在会写读书笔记、提问题，期末写课程论文时明显感觉思路顺了很多。社团里认识的朋友也成了我大学最稳固的社交圈。</p><p>给新生的建议是：社团不在多，在于能不能坚持一年以上。面试被刷很正常，不代表你不行，只是匹配度的问题。选一两个真正感兴趣的，认真做事，收获的技能和朋友会陪你很久。</p>', '从面试被刷到当上部长，社团教会我的比课堂多得多。', (SELECT id FROM categories WHERE name = '校园生活'), (SELECT id FROM users WHERE username = 'liuyang'), '/covers/articles/club-year.jpg', 358, 54, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '加入社团一年后，我收获了什么');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '校园夜跑打卡三十天，身体发生了什么变化', '<p>起因是体测一千米跑了五分多钟，差点不及格。我给自己定了一个小目标：每天晚上九点去操场跑三公里，不求速度，只求连续打卡三十天，下雨就改成在宿舍楼道爬楼梯。前三天小腿酸得下楼梯都扶墙，差点放弃。</p><p>第一周最难熬，跑一公里就想停。我改成跑走结合，跑四百米走一百米，配速放得很慢，听着播客不知不觉就跑完了。第二周开始能一口气跑完三公里，配速从八分钟提到了六分半，跑完之后出汗的感觉特别解压。</p><p>三十天下来，体重只掉了两公斤，但腰围明显小了一圈，裤子松了。最大的变化是睡眠，以前躺下要刷一小时手机，现在洗完澡沾枕头就睡，早上七点自然醒，上午的课也不犯困了。体测补测一千米跑进了四分半。</p><p>经验分享：装备不用贵，一双合脚的跑鞋足够；跑前热身五分钟，跑后拉伸，不然第二天腿会抗议；找个搭子互相监督，断签的概率会小很多。操场晚上人很多，氛围特别好，欢迎大家一起来夜跑。</p>', '每天晚上三公里坚持一个月，体重、睡眠和精神状态全变了。', (SELECT id FROM categories WHERE name = '校园生活'), (SELECT id FROM users WHERE username = 'sunlei'), '/covers/articles/night-run.jpg', 641, 98, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '校园夜跑打卡三十天，身体发生了什么变化');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '图书馆占座那些事：我的自习室生存指南', '<p>每到期末周，图书馆早上七点开门，七点十分好位置就没了。我观察了一个学期，总结出一套自习室生存指南，希望能帮大家少走弯路，也呼吁大家文明占座，不要用一本书占一天的位置。</p><p>找座的诀窍是错峰和捡漏。上午十点和下午三点是人流低谷，很多同学去上课会空出位置；四楼靠窗的单人座看起来抢手，其实五楼的长桌区光线更好、插座更多。研讨室可以提前在公众号预约，小组复习特别合适。</p><p>占座的底线是：离开不超过半小时，桌面留一张写了返回时间的纸条。学校清理占座物品不是针对谁，而是让资源流动起来。我见过用书包占座一整天人却不来的，旁边站着找不到座的同学，那种场面真的很尴尬。</p><p>最后说说高效自习：手机开勿扰模式放包里，用番茄钟切分时间，每四十五分钟起来接水走动。图书馆的氛围本身就是最好的专注力训练场，周围人都在学，你很难心安理得地刷视频。祝大家期末顺利，门门高分。</p>', '期末周图书馆一座难求，分享我的找座、占座和高效自习经验。', (SELECT id FROM categories WHERE name = '校园生活'), (SELECT id FROM users WHERE username = 'zhaomin'), '/covers/articles/library-seat.jpg', 512, 67, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '图书馆占座那些事：我的自习室生存指南');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '毕业季倒计时：和室友的最后一百天', '<p>开学那天四个女生拖着行李箱站在宿舍门口，互相客气地问你睡哪张床。转眼就到了大四，墙上的倒计时牌写着距离毕业还有一百天，我们决定把这段时间过得有仪式感一点，不留遗憾地告别。</p><p>我们列了一张清单：再去一次学校后山看日落，把食堂每个窗口吃一遍，在操场拍一组学士服照片，给四年里帮过我们的宿管阿姨送一束花。每完成一项就划掉一项，清单贴在门后，每天出门都能看到。</p><p>当然也有焦虑的时候。有人考研二战，有人秋招还没着落，有人准备出国。晚上熄灯后的卧谈会从聊八卦变成了聊未来，互相模拟面试、改简历、打气。宿舍大概就是这样，平时互相嫌弃，关键时刻最靠得住。</p><p>写这篇文章是想提醒学弟学妹，大学四年过得比想象中快。珍惜和室友相处的时间，矛盾能当面说开就别冷战，多拍点照片，毕业之后这些日常都会变成最珍贵的回忆。我们的一百天，才刚刚开始。</p>', '从大一的陌生人到无话不谈，记录我们宿舍的毕业倒计时。', (SELECT id FROM categories WHERE name = '校园生活'), (SELECT id FROM users WHERE username = 'lili'), '/covers/articles/graduation-countdown.jpg', 784, 132, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '毕业季倒计时：和室友的最后一百天');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '考研数学二轮复习：错题本到底怎么用', '<p>一轮复习结束时，我的错题本厚厚一本，错题抄得工工整整，但模考成绩一点没涨。后来我才意识到，抄错题只是自我感动，关键是分析错因和定期重做。二轮复习我换了方法，数学从九十多分提到了稳定一百二以上。</p><p>我的错题本只记三样东西：题目出处、错因分类、正确思路的一句话提示。错因分成概念不清、计算失误、方法没想到、审题漏条件四类。每周统计一次，哪类最多就专项补哪类。我的大头是计算失误，于是每天加练二十分钟限时计算。</p><p>重做节奏是三天、一周、一个月。重做时遮住答案完整写一遍，能独立做对就打勾，连续两次做对就可以划掉。划掉的题越来越多，成就感特别强，也能清楚看到自己的薄弱点在缩小。考前一个月只看还没划掉的题，效率极高。</p><p>工具上不用花哨，一个活页本足够，方便按章节增删。错题本的意义不是收藏错误，而是消灭错误。如果你的错题本越记越厚却从不回看，那它只是一本昂贵的笔记本。从今天起，给每道错题标上错因吧。</p>', '错题本不是抄题本，分享我二轮复习时真正有效的错题整理法。', (SELECT id FROM categories WHERE name = '学习心得'), (SELECT id FROM users WHERE username = 'chenjing'), '/covers/articles/math-review.jpg', 1056, 187, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '考研数学二轮复习：错题本到底怎么用');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '英语四六级听力精听法，亲测有效', '<p>我的英语听力曾经是四级最大的短板，听长对话基本靠猜。后来老师推荐了精听法，我坚持了两个月，六级听力只错了三个。方法不复杂，贵在坚持，分享给同样被听力折磨的同学。</p><p>精听的步骤是：选一段一到两分钟的真题音频，先完整听一遍把握大意，然后逐句听写，听不清的地方空着，反复听三到五遍，最后对照原文订正，把没听出来的连读、弱读标出来，再跟读模仿三遍。一段材料大概花四十分钟。</p><p>刚开始特别痛苦，一句话能空一半。但坚持两周后会明显感觉耳朵变灵了，以前糊成一团的语音开始能分辨出单词边界。我的经验是材料难度要略高于当前水平，真题最合适，不要一上来就听新闻，挫败感太强容易放弃。</p><p>时间安排上，每天四十分钟足够，放在早上或睡前都可以。精听加泛听结合，泛听可以用英文播客磨耳朵。听力没有捷径，但精听是性价比最高的笨办法，两个月后你会回来感谢现在的自己。</p>', '听力从听不懂到只错三个，我用的是笨但有效的精听练习。', (SELECT id FROM categories WHERE name = '学习心得'), (SELECT id FROM users WHERE username = 'zhaomin'), '/covers/articles/english-listening.jpg', 689, 94, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '英语四六级听力精听法，亲测有效');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '高数期末冲刺：两周从挂科边缘到八十五分', '<p>期中考试高数五十二分，我一度觉得这学期要挂了。离期末还有两周，我痛定思痛制定了冲刺计划，最后考了八十五分。把这套方法分享出来，希望能帮到同样在挂科边缘挣扎的同学。</p><p>第一步是摸清考点。把近三年期末真题找来，统计每章的出题频率和分值，极限、导数应用、定积分计算、级数是绝对大头，优先攻克。冷门章节只看基本概念，不恋战。复习顺序按分值从高到低，而不是按课本章节。</p><p>第二步是刷题方式。每天做一套真题的对应部分，限时完成，做完立刻订正，把错题涉及的公式和套路写在便利贴上贴墙。计算类题目一定要动手算，高数挂科很多不是不会，而是算错。常用积分公式和等价无穷小要背到条件反射。</p><p>最后三天回归课本例题和老师划的重点，很多期末题就是例题换个数字。考前一晚早点睡，状态比多刷一套题重要。两周逆袭的前提是真的投入，每天至少六小时。挂科边缘不可怕，放弃才可怕。</p>', '期中只考了五十二分，期末靠这套冲刺计划逆袭成功。', (SELECT id FROM categories WHERE name = '学习心得'), (SELECT id FROM users WHERE username = 'wangqiang'), '/covers/articles/calculus-sprint.jpg', 934, 156, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '高数期末冲刺：两周从挂科边缘到八十五分');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '番茄工作法实测：专注力真的能练出来吗', '<p>我一直觉得自己专注力差，写作业十分钟就想摸手机。听说番茄工作法能训练专注，我决定实测四十五天：二十五分钟专注加五分钟休息，四个番茄后长休二十分钟，用一款简单的计时软件记录每天完成的番茄数。</p><p>前一周非常难受，二十五分钟像一小时那么长，脑子里全是想刷的视频。我把手机放到另一个房间，只留纸笔和电脑，慢慢才熬过来。第二周开始能完整坐满一个番茄，第三周尝试把时长延长到四十分钟，居然也坚持下来了。</p><p>数据上看，第一周每天平均完成六个番茄，第四周能完成十个，写论文的产出从每天八百字涨到两千字。更重要的是心理变化：以前面对大任务就焦虑拖延，现在会先拆成番茄，告诉自己只专注二十五分钟，启动成本低了很多。</p><p>我的结论是专注力确实能练，但番茄法不是魔法，它本质是帮你建立仪式感和反馈。休息时不要刷短视频，那会让大脑更难回到状态，起来走动、喝水、看远处效果最好。想试的同学从每天四个番茄开始，别贪多。</p>', '用番茄钟坚持了四十五天，记录专注力的真实变化。', (SELECT id FROM categories WHERE name = '学习心得'), (SELECT id FROM users WHERE username = 'liuyang'), '/covers/articles/pomodoro.jpg', 447, 61, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '番茄工作法实测：专注力真的能练出来吗');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '如何读一本专业书：我的三遍阅读法', '<p>专业书和小说不一样，从第一页逐字读到最后往往坚持不到第三章。我摸索出一套三遍阅读法，读完过操作系统、数据库系统概念等好几本大部头，分享给想啃专业书的同学。</p><p>第一遍只看骨架：目录、前言、每章小结和图表，目标是搞清这本书讲什么、章节之间什么关系，一到两小时搞定。看完骨架再决定哪些章节精读、哪些略读，避免在不重要的细节上耗光热情。</p><p>第二遍精读重点章节，边读边做笔记，但笔记只记自己的理解和疑问，不抄原文。遇到看不懂的地方先标记跳过，很多概念在后面章节会自然解开。配合课后习题或代码实验，理解会深一层，比如读数据库时亲手建表查询。</p><p>第三遍是输出：用思维导图复述全书结构，或者写一篇博客讲给别人听。能讲清楚才算真懂，讲不清的地方就是知识漏洞，回头补。读书的终点不是读完，而是能用。三遍法看似慢，其实比假装读完快得多。</p>', '专业书读不下去怎么办？分享我坚持了三年的三遍阅读法。', (SELECT id FROM categories WHERE name = '学习心得'), (SELECT id FROM users WHERE username = 'zhangwei'), '/covers/articles/reading-method.jpg', 398, 58, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '如何读一本专业书：我的三遍阅读法');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '考研择校避坑指南：数据比感觉更重要', '<p>考研圈有句话，选择大于努力。我备考时花了两周专门研究择校，最后上岸了目标院校。把收集数据的方法和踩过的坑分享出来，希望学弟学妹别只凭名校情结做决定。</p><p>要查的数据有五类：近三年复试线和录取最低分、报录比、推免占比、专业课真题难度、复试刷人比例。这些在学校研究生院官网和研招网都能查到，论坛经验帖只能作参考。尤其注意推免占比，统考名额被推免占掉大半的学校要慎重。</p><p>几个常见的坑：一是只看复试线不看录取均分，有些学校复试线低但录取的都是高分；二是大小年，去年爆冷的学校今年往往扎堆报考；三是专业课压分，某些学校专业课平均分只有九十多，调剂时非常吃亏，要提前打听。</p><p>我的建议是做一张对比表，把五所候选学校的数据列齐，再结合自己的模考水平分冲、稳、保三档，九月预报名前定下来就别再摇摆。择校花的时间，是考研全程性价比最高的投入。</p>', '择校决定考研成败的一半，分享我收集数据的方法和避坑经验。', (SELECT id FROM categories WHERE name = '学习心得'), (SELECT id FROM users WHERE username = 'sunlei'), '/covers/articles/school-choice.jpg', 872, 129, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '考研择校避坑指南：数据比感觉更重要');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '笔记软件大横评：手写和电子到底选哪个', '<p>大学两年我试过纸质笔记本、平板手写、Notion和Obsidian，每次换工具都以为找到了终极方案。折腾一圈后发现，没有最好的工具，只有最适合场景的工具。分享我的真实使用感受。</p><p>课堂笔记我站平板手写。老师讲得快，公式图表多，手写跟得上，写完自动同步云端，期末按关键词搜索就能定位。缺点是字丑的人写完自己都认不出，复习时还得整理一遍。纸质笔记本胜在仪式感和不分心，但查找太痛苦。</p><p>知识管理我用双链笔记。把课程概念拆成卡片互相链接，复习时能顺着链接把知识网络走一遍，写论文找素材也方便。但它学习成本高，插件装多了容易陷入折腾工具、忘记学习的陷阱，我就曾经花一周调主题配色。</p><p>我的最终方案是混合制：课堂用平板手写，课后把重点整理进双链笔记，读书笔记和灵感用手机备忘录随手记。工具是为学习服务的，如果整理笔记的时间超过学习本身，就该简化了。大家都在用什么工具，评论区交流一下。</p>', '用了两年四款笔记工具后，我的结论是各有适用场景。', (SELECT id FROM categories WHERE name = '学习心得'), (SELECT id FROM users WHERE username = 'wuhao'), '/covers/articles/notes-apps.jpg', 356, 47, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '笔记软件大横评：手写和电子到底选哪个');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '从零搭建个人博客：Spring Boot加Vue全记录', '<p>一直想有个自己的博客，记录学习笔记和项目经验。今年终于动手，用Spring Boot做后端、Vue3做前端，花了三个周末搭完并部署上线。这篇文章复盘整个过程，给想练手的同学一个参考路线。</p><p>后端选型上，Spring Boot加MyBatis-Plus开发效率很高，用户、文章、评论、标签几张表很快就建好了。登录用JWT，密码BCrypt加密，接口统一返回格式。最大的坑是跨域和图片上传，前者靠配置类解决，后者我直接用了对象存储，省得自己维护文件服务。</p><p>前端用Vue3加Element Plus，文章列表、详情、Markdown编辑器、后台管理一应俱全。状态管理用Pinia，路由守卫处理登录拦截。踩过的坑包括富文本内容渲染的XSS防护、分页参数不一致、以及打包后静态资源路径404，都是细节但很磨人。</p><p>部署用了免费的云服务，前端静态托管、后端容器、数据库用云MySQL，域名和HTTPS也都配齐了。整个项目最大的收获不是技术本身，而是走完了一个产品从想法到上线的全流程。代码已开源，欢迎来交流，也欢迎大家访问我的博客留言。</p>', '前后端分离博客从立项到部署的完整复盘，含踩坑清单。', (SELECT id FROM categories WHERE name = '技术分享'), (SELECT id FROM users WHERE username = 'zhangwei'), '/covers/articles/build-blog.jpg', 1218, 203, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '从零搭建个人博客：Spring Boot加Vue全记录');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT 'MySQL索引失效的七种常见写法', '<p>面试被问到索引失效，我只答出两种，回来专门整理了一遍。结合自己的项目经验，总结七种最常见的索引失效写法，每种都附了验证方法，建议收藏慢慢看。</p><p>第一种是对索引列使用函数，比如对创建时间用日期函数截取，索引就用不上了，应该改成范围查询。第二种是隐式类型转换，字段是字符串却传数字参数，数据库会逐行转换。第三种是模糊查询以百分号开头，前缀匹配失效。</p><p>第四种是联合索引不遵循最左前缀，跳过第一列直接查第二列。第五种是范围查询后的列失效，联合索引里范围列后面的列用不上。第六种是使用不等于或否定条件时优化器可能放弃索引。第七种是数据量太小或区分度太低，优化器认为全表扫描更快，这其实不算失效。</p><p>验证方法是用执行计划看是否走索引、扫描行数多少，养成写完SQL先看执行计划的习惯。索引不是建得越多越好，每个索引都有维护成本。理解原理比背结论重要，面试官追问时能讲清为什么才是关键。</p>', '明明建了索引却不走，总结七种最常见的索引失效场景。', (SELECT id FROM categories WHERE name = '技术分享'), (SELECT id FROM users WHERE username = 'wangqiang'), '/covers/articles/mysql-index.jpg', 763, 118, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = 'MySQL索引失效的七种常见写法');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '前端工程化入门：Vite为什么这么快', '<p>我们课程项目的构建工具从Webpack换到Vite后，冷启动从四十秒变成一秒，热更新几乎无感。这篇文章用通俗的方式讲讲Vite快的原因，适合刚接触前端工程化的同学。</p><p>Webpack的思路是先打包再启动：项目越大，要处理的模块越多，启动越慢。Vite反过来，利用浏览器原生支持ES模块的特性，开发时不打包，浏览器请求哪个模块，服务器就即时编译返回哪个，所以启动几乎瞬间完成。</p><p>依赖预构建是另一个关键。第三方库用esbuild提前打包成单个模块，esbuild用Go语言编写，速度比传统工具快几十倍。热更新时Vite只重新编译改动的那一个模块，并通过WebSocket通知浏览器局部刷新，不用整页重载。</p><p>生产环境Vite用Rollup打包，产物质量有保证。迁移成本也不高，配置文件比Webpack简洁很多。我的建议是新项目直接上Vite，老项目评估插件兼容性后再迁移。理解工具背后的原理，面试时也能聊得有深度。</p>', '从Webpack迁移到Vite后，启动时间从四十秒降到一秒，聊聊原理。', (SELECT id FROM categories WHERE name = '技术分享'), (SELECT id FROM users WHERE username = 'lili'), '/covers/articles/vite-fast.jpg', 592, 87, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '前端工程化入门：Vite为什么这么快');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT 'Git协作规范：我们小组踩过的坑', '<p>课程项目五个人一起开发，前三天光解决代码冲突就花了一半时间。后来我们定了一套协作规范，效率立刻上来了。把踩过的坑和规范分享出来，适合第一次团队开发的同学。</p><p>最大的坑是所有人直接往主分支提交，冲突不断还互相覆盖。规范第一条：主分支只合并不直接提交，每人开自己的功能分支，命名带上功能和姓名，比如功能-登录-张三。合并前先拉取最新主分支，在自己分支上解决冲突。</p><p>提交信息也要规范。我们约定格式是类型加简短说明，比如新增、修复、优化开头，方便回溯。一次提交只做一件事，不要把改样式和改逻辑混在一起，出问题时很难定位。提交前自己先跑一遍项目，编译不过的代码不许推。</p><p>还有两个小习惯：每天开工先同步代码，收工前把进度推到远程分支；配置文件和依赖目录写进忽略名单，避免把本地环境带进仓库。Git协作的本质是沟通，规范越简单越容易坚持。祝大家的课程项目都顺利交付。</p>', '课程项目五个人协作两周，总结出这份Git避坑规范。', (SELECT id FROM categories WHERE name = '技术分享'), (SELECT id FROM users WHERE username = 'wuhao'), '/covers/articles/git-team.jpg', 431, 63, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = 'Git协作规范：我们小组踩过的坑');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT 'Redis缓存穿透、击穿、雪崩一次讲清', '<p>缓存穿透、击穿、雪崩是后端面试的常客，很多人背了定义却分不清。这篇文章用奶茶店排队的例子讲清三者的区别和解决方案，看完保证能自己复述。</p><p>缓存穿透是查一个根本不存在的数据，缓存里没有，请求每次都打到数据库，恶意攻击常用这招。好比有人反复点菜单上没有的奶茶，店员每次都要去后厨确认。解法是缓存空值，或者用布隆过滤器提前拦截不存在的请求。</p><p>缓存击穿是某个热点数据刚好过期，瞬间大量请求涌向数据库。好比爆款奶茶刚下架，排队的人全去问后厨。解法是热点数据永不过期，或者加互斥锁，只让一个请求去查数据库重建缓存，其他人等结果。</p><p>缓存雪崩是大量缓存同时过期，数据库被瞬间压垮。好比全店奶茶同一时间下架，所有顾客都涌向后厨。解法是给过期时间加随机值错开高峰，配合多级缓存和限流降级。记住三者的触发条件不同，解法自然就分清了。</p>', '面试高频题，用生活化的例子讲清三个缓存问题的区别和解法。', (SELECT id FROM categories WHERE name = '技术分享'), (SELECT id FROM users WHERE username = 'liuyang'), '/covers/articles/redis-cache.jpg', 688, 104, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = 'Redis缓存穿透、击穿、雪崩一次讲清');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '校园摄影入门：手机也能拍出大片感', '<p>很多同学觉得摄影要先买相机，其实手机完全够用。我用手机拍了一年校园，照片还被学校公众号采用过。分享几个立刻能用的技巧，帮你把日常照片拍出大片感。</p><p>第一是光线。清晨和傍晚的黄金时段光线最柔和，教学楼、湖边、林荫道在这个时候随便拍都好看。正午顶光最难看，人物脸上一半阴影，尽量避开。逆光拍剪影也是校园出片利器，傍晚的操场和图书馆台阶都很适合。</p><p>第二是构图。打开手机的九宫格辅助线，把主体放在交叉点上；用走廊、楼梯、树枝做引导线，画面立刻有纵深感；留白不要怕，大面积天空配一个小小的人影，氛围感拉满。拍建筑时蹲低一点仰拍，气势完全不同。</p><p>第三是后期。手机自带编辑就够了，适当提高对比度和饱和度，裁掉杂乱边缘。不要过度滤镜，真实的校园色彩本身就很美。摄影的本质是观察，带着发现美的眼睛走路，校园每天都不一样。欢迎在评论区晒你的校园照片。</p>', '不用买相机，用手机记录校园四季的构图和光线技巧。', (SELECT id FROM categories WHERE name = '娱乐休闲'), (SELECT id FROM users WHERE username = 'chenjing'), '/covers/articles/campus-photo.jpg', 527, 89, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '校园摄影入门：手机也能拍出大片感');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '周末去哪儿：学校周边三条宝藏路线', '<p>每个周末都纠结去哪儿玩，远了累、近了无聊。我把学校周边探索了一遍，整理出三条宝藏路线，公交直达、半天搞定、人均不超过五十块，适合和室友或朋友一起出门透气。</p><p>路线一是老城漫步：坐公交到老街，吃一碗本地人排队的豆腐脑，逛逛旧书市场和手作小店，最后去城墙公园看日落。整条路线慢慢走三小时，拍照特别出片，还能淘到便宜的二手书和唱片。</p><p>路线二是湖边骑行：学校门口共享单车出发，沿湖骑行道一圈约八公里，中间有观鸟台和草坪可以野餐。建议下午四点出发，骑到对岸正好看晚霞，带点零食和野餐垫，成本几乎为零，运动量也达标了。</p><p>路线三是文艺打卡：市美术馆免费开放，旁边就是独立书店和咖啡馆集中的街区。看完展去书店盖章，再喝杯手冲，周末的仪式感拉满。出门前记得查开放时间，带好学生证，很多场馆学生免费。</p>', '不想宅宿舍又不想花大钱，这三条半日游路线亲测好玩。', (SELECT id FROM categories WHERE name = '娱乐休闲'), (SELECT id FROM users WHERE username = 'zhaomin'), '/covers/articles/weekend-routes.jpg', 603, 95, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '周末去哪儿：学校周边三条宝藏路线');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '宿舍歌单分享：写代码时我循环的十首歌', '<p>写代码时听什么歌是个学问：太燃了容易分心，太静了又犯困。我试了大半年，整理出一份循环歌单，节奏稳定、歌词不抢戏，特别适合编程和写作业时当背景音。</p><p>歌单以纯音乐和轻电子为主。久石让的钢琴曲适合攻坚难题，心能静下来；一些独立音乐人的吉他指弹适合日常编码，旋律有记忆点但不吵。偶尔加两首节奏明快的城市流行，提神效果比咖啡还好。</p><p>我的经验是歌单长度控制在一小时左右，循环播放形成条件反射，一听前奏就进入状态，这其实是一种专注力锚点。音量开到刚好盖住环境噪音即可，歌词多的歌尽量避开，写代码时大脑处理语言的带宽很宝贵。</p><p>最后提醒，戴耳机久了记得休息耳朵，每小时摘下来活动一下。歌单我整理在评论区了，大家有私藏的专注歌单也欢迎分享，让我们把宿舍变成最有氛围的自习室。</p>', '写代码需要专注又不无聊，分享我的私藏循环歌单。', (SELECT id FROM categories WHERE name = '娱乐休闲'), (SELECT id FROM users WHERE username = 'wuhao'), '/covers/articles/coding-playlist.jpg', 374, 56, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '宿舍歌单分享：写代码时我循环的十首歌');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '经典电影补课清单：这五部值得二刷', '<p>大学是补电影最好的时期，时间相对自由，又能和室友一起讨论。我精选了五部值得二刷的经典，每部都能带来不同的思考，周末不知道看什么时照着清单来就行。</p><p>科幻类首推两千年太空漫游，画面和配乐放到今天依然震撼，关于人工智能的讨论超前了几十年。另一部是星际穿越，亲情线和硬科幻结合得极好，二刷时注意细节伏笔，会有全新的理解。</p><p>剧情类推荐肖申克的救赎，关于希望和坚持，低谷期看特别有力量；楚门的世界则让人反思真实与表演，在短视频时代看别有意味。动画类选千与千寻，成长主题跨越年龄，每次看都有新感动。</p><p>观影小建议：关灯、用大屏、手机静音，仪式感能让体验翻倍。看完和朋友聊聊各自的理解，或者写几句短评，电影的后劲会更长。大家心中的必看清单是什么，评论区交换一下。</p>', '从科幻到剧情，精选五部适合大学生二刷的经典电影。', (SELECT id FROM categories WHERE name = '娱乐休闲'), (SELECT id FROM users WHERE username = 'lili'), '/covers/articles/movie-list.jpg', 716, 121, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '经典电影补课清单：这五部值得二刷');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '羽毛球场约球指南：新手如何融入球局', '<p>我大一时羽毛球水平停留在公园老大爷阶段，想打球又怕拖后腿，站在场边看了好几次。后来慢慢融入了固定球局，现在每周打三次。分享新手融入球局的经验，希望能帮到同样社恐的同学。</p><p>第一步是选对场子。学校羽毛球馆有新手场和高手场之分，先去新手场打双打，压力小很多。装备不用一步到位，一双防滑的运动鞋加一把入门拍足够，等确定热爱再升级。记得自带球，这是球场礼仪。</p><p>第二步是态度。新手最受欢迎的品质不是技术，是积极跑动和主动捡球。失误了大方道歉，队友打出好球及时夸。双打站位先学最基础的前后站位，轮转规则搞懂了，队友会愿意带你打。进步快的人往往是因为场次多。</p><p>第三步是坚持和保护。固定每周两到三次，水平肉眼可见地涨。打前热身、打后拉伸，膝盖和手腕要保护好。运动带来的朋友和快乐，是大学生活很重要的部分，勇敢迈出第一步吧。</p>', '从不敢上场到每周固定球局，新手融入羽毛球圈的经验谈。', (SELECT id FROM categories WHERE name = '娱乐休闲'), (SELECT id FROM users WHERE username = 'sunlei'), '/covers/articles/badminton.jpg', 342, 49, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '羽毛球场约球指南：新手如何融入球局');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '探店记录：校门口那家开了十年的面馆', '<p>校门口巷子深处有一家不起眼的面馆，没有招牌灯箱，门口只挂一块木牌。我大一被学长带去吃了一次，从此成了常客。老板说这家店开了十年，靠的全是回头客和口口相传。</p><p>招牌是牛肉面，汤头每天凌晨现熬，牛肉炖得软烂入味，面条是手工擀的，筋道有嚼劲，一碗才十二块。隐藏吃法是加一份卤蛋和一碟泡菜，泡菜是老板娘自己腌的，酸辣开胃，配面绝了。冬天来一碗，浑身都暖和。</p><p>这家店最打动我的是人情味。老板记得每个常客的口味，我进门不用说话，他就喊老样子多加香菜。期末复习周他还给学生免费加面，说吃饱了才有力气考试。这种小店，是大学城独有的人间烟火气。</p><p>地址在校门口右转第二条巷子，营业到晚上十点。饭点人多要拼桌，建议错峰。希望这样的小店能一直开下去，也希望大家多支持学校周边认真做吃食的商家。你们学校门口有什么宝藏小店，评论区安利一下。</p>', '藏在校门口巷子里的老面馆，十块钱吃出家的味道。', (SELECT id FROM categories WHERE name = '娱乐休闲'), (SELECT id FROM users WHERE username = 'wangqiang'), '/covers/articles/noodle-shop.jpg', 558, 83, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '探店记录：校门口那家开了十年的面馆');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '秋招时间线全梳理：大三暑假就要开始准备', '<p>很多同学以为秋招是九月的事，结果八月提前批就结束了。我去年完整走完秋招，拿到三个offer，把时间线梳理出来，大三的同学现在就可以对照准备了。</p><p>大三下学期到暑假是准备期：打磨简历、刷笔试题、补项目经历。七月开始有企业的提前批，免笔试直通面试，是上岸的好机会。八月到九月是网申高峰，岗位最多，要海投但也要有针对性，每家公司简历微调关键词。</p><p>九月到十月是笔试面试密集期，经常一天两场，要提前练好自我介绍和项目讲述。十月底开始发offer，十一月补录，十二月基本收尾。整个过程强度很大，建议提前和导师沟通好时间，课程安排留出弹性。</p><p>几个提醒：建立投递台账记录每家进度，避免重复投和错过笔试；笔试用自己的电脑提前装好环境；心态要稳，被拒是常态，我投了八十家才拿到第一个offer。秋招拼的是准备和坚持，早开始的人优势巨大。</p>', '秋招不是秋天才开始，完整时间线和每个阶段的任务清单。', (SELECT id FROM categories WHERE name = '求职招聘'), (SELECT id FROM users WHERE username = 'zhaomin'), '/covers/articles/autumn-recruit.jpg', 1093, 174, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '秋招时间线全梳理：大三暑假就要开始准备');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '简历改了八版后，我总结的五个原则', '<p>我的简历第一版投出去二十份，面试邀约一个都没有。后来请学长和老师轮流帮我改，前后改了八版，邀约率明显提升。总结五个原则，分享给正在写简历的同学。</p><p>第一，一页纸原则。应届生经历有限，一页足够，两页反而显得注水。第二，结果量化。不要写负责了公众号运营，要写三个月涨粉两千、阅读量翻倍，数字最有说服力。第三，动词开头，用主导、搭建、优化代替参与、协助。</p><p>第四，针对岗位定制。投产品岗就突出用户调研和数据分析，投开发岗就突出技术栈和项目难点，一份简历投所有岗位是大忌。第五，排版干净，字体统一，重点加粗，文件用PDF命名为姓名加岗位，方便HR归档。</p><p>最后提醒，简历上的每句话都要经得起追问，写了的技能要能讲出细节，造假是红线。改简历的过程也是复盘大学经历的过程，越早开始，越知道自己缺什么、该补什么。祝大家都能拿到心仪的面试邀约。</p>', '从石沉大海到面试邀约不断，简历优化的实战原则分享。', (SELECT id FROM categories WHERE name = '求职招聘'), (SELECT id FROM users WHERE username = 'chenjing'), '/covers/articles/resume-tips.jpg', 847, 136, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '简历改了八版后，我总结的五个原则');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT 'Java后端面试高频题：集合与并发篇', '<p>秋招面了十几家Java后端，集合与并发是必问区。这篇文章整理高频问题和答题思路，不是背答案，而是讲清面试官想考察什么，帮大家准备得更有针对性。</p><p>集合部分最爱问HashMap：底层结构、扩容机制、为什么线程不安全、和ConcurrentHashMap的区别。答题时要讲清数组加链表加红黑树的设计原因，以及扰动函数如何减少哈希冲突。只背结论容易被追问倒，理解设计动机才能应对连环问。</p><p>并发部分高频题包括线程池参数如何设置、synchronized和Lock的区别、volatile的作用、AQS的原理。线程池要能结合业务场景谈，比如CPU密集和IO密集的线程数设置不同，这类结合实践的回答最加分。</p><p>准备方法上，我建议每个知识点都亲手写代码验证，比如自己实现一个简易版HashMap或线程池。面试前把项目里用到的并发场景梳理一遍，能讲出真实案例比背八股强得多。祝大家面试顺利，offer拿到手软。</p>', '整理了面试被问最多的集合与并发问题，附答题思路。', (SELECT id FROM categories WHERE name = '求职招聘'), (SELECT id FROM users WHERE username = 'zhangwei'), '/covers/articles/java-interview.jpg', 925, 148, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = 'Java后端面试高频题：集合与并发篇');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '实习投递复盘：投了六十家之后的心得', '<p>找暑期实习时我投了六十家公司，前三十家石沉大海，后来调整策略，拿到了两家大厂的面试和一个offer。把复盘心得分享出来，希望能帮学弟学妹少走弯路。</p><p>前期的问题是海投不筛选，岗位匹配度低，简历又是通用版，HR扫一眼就过了。后来我改成精选投递：每周研究五家目标公司的岗位要求，把简历和项目经历往要求上靠，投递量降了，回复率反而上来了。</p><p>渠道上，内推的回复率远高于官网海投。不要不好意思找学长学姐内推，大多数人都愿意帮忙，记得附上简历和简短自我介绍，方便对方转发。学校的就业公众号和宣讲会也是好渠道，现场投递有时能直接面试。</p><p>心态方面，投递是概率游戏，被拒不代表你不行，可能只是岗位招满了。建立台账、定期复盘、持续补技能，把找实习当成一个项目来管理。我的经历证明，策略对了，六十家的经验不会白费。</p>', '从海投无音讯到拿到大厂实习，复盘投递策略的调整过程。', (SELECT id FROM categories WHERE name = '求职招聘'), (SELECT id FROM users WHERE username = 'liuyang'), '/covers/articles/internship-hunt.jpg', 634, 92, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '实习投递复盘：投了六十家之后的心得');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '群面无领导小组讨论，到底在考察什么', '<p>群面是很多同学的噩梦，怕抢不到话，又怕说错话。我秋招参加了五场无领导小组讨论，从全程沉默到被选为汇报人，慢慢摸清了面试官到底在看什么，分享给大家。</p><p>面试官考察的不是谁声音大，而是团队协作能力：能不能倾听、能不能推进讨论、能不能整合观点。抢着当领导者但压制别人的人，往往第一个被淘汰。有效的角色包括框架提出者、时间管理者、观点总结者，选适合自己的。</p><p>实用技巧有三条：开局先花一分钟理清题目再发言，避免跑偏；发言要有结构，先结论后理由，控制在一分钟内；主动cue没说话的同学，既显格局又推进讨论。记录员和汇报人是加分角色，但汇报要忠实呈现团队结论。</p><p>最后提醒，群面是团队作战，全组被淘汰的情况很常见，内耗的组谁都过不了。把目标定为让团队产出好方案，个人的表现自然会被看见。平时多参加小组作业和社团讨论，就是最好的练习。</p>', '参加了五场群面后，总结出面试官的观察维度和实用技巧。', (SELECT id FROM categories WHERE name = '求职招聘'), (SELECT id FROM users WHERE username = 'wuhao'), '/covers/articles/group-interview.jpg', 471, 68, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '群面无领导小组讨论，到底在考察什么');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status)
SELECT '拿到offer之后：签三方前要确认的细节', '<p>拿到offer的喜悦过后，签三方时千万别糊涂。我签约前特意请教了就业中心的老师，整理了要确认的细节清单，分享给即将签约的同学，避免踩坑。</p><p>第一确认薪资构成：月薪是固定还是含绩效，年终奖几个月、发放条件是什么，五险一金的缴纳基数和比例。口头承诺要落到书面，offer邮件和三方协议上的数字要一致，有疑问当场问HR，不要不好意思。</p><p>第二确认工作地点和岗位。有些公司签约时只写城市大类，入职分配可能去异地。岗位名称和职责也要明确，避免入职后被调到完全不相关的部门。试用期时长和试用期工资比例，法律有明确规定，低于八折要警惕。</p><p>第三了解违约条款。考研考公成功、或者拿到更好的offer想解约，违约金多少、流程怎么走，提前心里有数。签完三方记得拍照留存，学校就业系统及时登记。签约是职场第一课，认真对待是对自己负责。</p>', '签三方不是走形式，这几个细节确认清楚再签字。', (SELECT id FROM categories WHERE name = '求职招聘'), (SELECT id FROM users WHERE username = 'sunlei'), '/covers/articles/sign-offer.jpg', 689, 97, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '拿到offer之后：签三方前要确认的细节');

-- 文章标签关联：按文章标题+标签名子查询，INSERT IGNORE 幂等（每篇新文章至少 2 个标签）
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('宿舍', '生活') WHERE a.title = '宿舍改造记：把四人间住出幸福感';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('美食', '校园') WHERE a.title = '食堂窗口测评：这五家我能连吃一个月';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('社团', '校园日常') WHERE a.title = '加入社团一年后，我收获了什么';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('运动', '生活') WHERE a.title = '校园夜跑打卡三十天，身体发生了什么变化';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('校园', '读书') WHERE a.title = '图书馆占座那些事：我的自习室生存指南';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('宿舍', '校园') WHERE a.title = '毕业季倒计时：和室友的最后一百天';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('考研', '学习') WHERE a.title = '考研数学二轮复习：错题本到底怎么用';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('学习', '生活') WHERE a.title = '英语四六级听力精听法，亲测有效';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('学习', '校园') WHERE a.title = '高数期末冲刺：两周从挂科边缘到八十五分';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('学习', '生活') WHERE a.title = '番茄工作法实测：专注力真的能练出来吗';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('读书', '学习') WHERE a.title = '如何读一本专业书：我的三遍阅读法';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('考研', '学习') WHERE a.title = '考研择校避坑指南：数据比感觉更重要';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('学习', '科技') WHERE a.title = '笔记软件大横评：手写和电子到底选哪个';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('后端', '前端', '编程') WHERE a.title = '从零搭建个人博客：Spring Boot加Vue全记录';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('数据库', '后端') WHERE a.title = 'MySQL索引失效的七种常见写法';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('前端', 'Vue', '编程') WHERE a.title = '前端工程化入门：Vite为什么这么快';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('编程', '科技') WHERE a.title = 'Git协作规范：我们小组踩过的坑';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('后端', '数据库', 'Java') WHERE a.title = 'Redis缓存穿透、击穿、雪崩一次讲清';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('摄影', '校园日常') WHERE a.title = '校园摄影入门：手机也能拍出大片感';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('旅行', '校园') WHERE a.title = '周末去哪儿：学校周边三条宝藏路线';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('音乐', '生活') WHERE a.title = '宿舍歌单分享：写代码时我循环的十首歌';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('电影', '生活') WHERE a.title = '经典电影补课清单：这五部值得二刷';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('运动', '社团') WHERE a.title = '羽毛球场约球指南：新手如何融入球局';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('美食', '旅行') WHERE a.title = '探店记录：校门口那家开了十年的面馆';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('实习', '面试') WHERE a.title = '秋招时间线全梳理：大三暑假就要开始准备';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('面试', '实习') WHERE a.title = '简历改了八版后，我总结的五个原则';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('面试', '后端', 'Java') WHERE a.title = 'Java后端面试高频题：集合与并发篇';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('实习', '面试') WHERE a.title = '实习投递复盘：投了六十家之后的心得';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('面试', '社团') WHERE a.title = '群面无领导小组讨论，到底在考察什么';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('实习', '校园') WHERE a.title = '拿到offer之后：签三方前要确认的细节';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('校园日常') WHERE a.title = '我的大学生活';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('前端', '编程') WHERE a.title = 'Vue3学习笔记';
INSERT IGNORE INTO article_tags (article_id, tag_id) SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('后端', '编程') WHERE a.title = 'Java后端开发入门';

-- 新增评论：按 (article_id, content) 判重；回复的 parent_id 按同文章父评论 content 子查询
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '床底带轮子的扁箱太实用了，我们宿舍也刚买，打扫卫生方便多了', 0, 1 FROM articles a JOIN users u ON u.username = 'wangqiang'
WHERE a.title = '宿舍改造记：把四人间住出幸福感' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '床底带轮子的扁箱太实用了，我们宿舍也刚买，打扫卫生方便多了');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '对对对，而且换季衣服全塞进去，衣柜立刻空出一半', p.id, 1 FROM articles a JOIN users u ON u.username = 'chenjing' JOIN comments p ON p.article_id = a.id AND p.content = '床底带轮子的扁箱太实用了，我们宿舍也刚买，打扫卫生方便多了'
WHERE a.title = '宿舍改造记：把四人间住出幸福感' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '对对对，而且换季衣服全塞进去，衣柜立刻空出一半');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '黄焖鸡我投一票，汤汁拌饭真的绝，就是排队太久了', 0, 1 FROM articles a JOIN users u ON u.username = 'lili'
WHERE a.title = '食堂窗口测评：这五家我能连吃一个月' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '黄焖鸡我投一票，汤汁拌饭真的绝，就是排队太久了');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '补充一个，三食堂的煎饼果子早上排队最长，但值得', 0, 1 FROM articles a JOIN users u ON u.username = 'sunlei'
WHERE a.title = '食堂窗口测评：这五家我能连吃一个月' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '补充一个，三食堂的煎饼果子早上排队最长，但值得');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '被街舞社刷掉太真实了，我也是面试了三个才进一个', 0, 1 FROM articles a JOIN users u ON u.username = 'zhaomin'
WHERE a.title = '加入社团一年后，我收获了什么' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '被街舞社刷掉太真实了，我也是面试了三个才进一个');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '哈哈同是天涯沦落人，不过后来发现适合自己的才是最好的', p.id, 1 FROM articles a JOIN users u ON u.username = 'liuyang' JOIN comments p ON p.article_id = a.id AND p.content = '被街舞社刷掉太真实了，我也是面试了三个才进一个'
WHERE a.title = '加入社团一年后，我收获了什么' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '哈哈同是天涯沦落人，不过后来发现适合自己的才是最好的');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '跑走结合这个方法好，我之前一上来就猛跑，膝盖直接抗议', 0, 1 FROM articles a JOIN users u ON u.username = 'wuhao'
WHERE a.title = '校园夜跑打卡三十天，身体发生了什么变化' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '跑走结合这个方法好，我之前一上来就猛跑，膝盖直接抗议');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '夜跑搭子招募中，晚上九点操场见，有人一起吗', 0, 1 FROM articles a JOIN users u ON u.username = 'chenjing'
WHERE a.title = '校园夜跑打卡三十天，身体发生了什么变化' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '夜跑搭子招募中，晚上九点操场见，有人一起吗');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '留纸条写返回时间这个习惯应该推广，太有素质了', 0, 1 FROM articles a JOIN users u ON u.username = 'zhangwei'
WHERE a.title = '图书馆占座那些事：我的自习室生存指南' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '留纸条写返回时间这个习惯应该推广，太有素质了');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '五楼长桌区确实宝藏，我期末周都在那儿，插座管够', p.id, 1 FROM articles a JOIN users u ON u.username = 'zhaomin' JOIN comments p ON p.article_id = a.id AND p.content = '留纸条写返回时间这个习惯应该推广，太有素质了'
WHERE a.title = '图书馆占座那些事：我的自习室生存指南' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '五楼长桌区确实宝藏，我期末周都在那儿，插座管够');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '看哭了，我们宿舍也在列清单，后山日落还没去成', 0, 1 FROM articles a JOIN users u ON u.username = 'chenjing'
WHERE a.title = '毕业季倒计时：和室友的最后一百天' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '看哭了，我们宿舍也在列清单，后山日落还没去成');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '学姐加油，秋招和考研都会顺利的', 0, 1 FROM articles a JOIN users u ON u.username = 'wangqiang'
WHERE a.title = '毕业季倒计时：和室友的最后一百天' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '学姐加油，秋招和考研都会顺利的');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '错因分类这个思路太对了，我统计完发现自己一半错在计算', 0, 1 FROM articles a JOIN users u ON u.username = 'sunlei'
WHERE a.title = '考研数学二轮复习：错题本到底怎么用' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '错因分类这个思路太对了，我统计完发现自己一半错在计算');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '计算失误真的可以靠限时练改善，坚持两周就有感觉', p.id, 1 FROM articles a JOIN users u ON u.username = 'chenjing' JOIN comments p ON p.article_id = a.id AND p.content = '错因分类这个思路太对了，我统计完发现自己一半错在计算'
WHERE a.title = '考研数学二轮复习：错题本到底怎么用' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '计算失误真的可以靠限时练改善，坚持两周就有感觉');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '精听第一周空一半太真实了，我当时差点把耳机摔了', 0, 1 FROM articles a JOIN users u ON u.username = 'liuyang'
WHERE a.title = '英语四六级听力精听法，亲测有效' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '精听第一周空一半太真实了，我当时差点把耳机摔了');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '请问材料用真题的话，听力原文在哪里找比较全', 0, 1 FROM articles a JOIN users u ON u.username = 'wuhao'
WHERE a.title = '英语四六级听力精听法，亲测有效' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '请问材料用真题的话，听力原文在哪里找比较全');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '按分值复习而不是按章节，这个顺序调整太关键了', 0, 1 FROM articles a JOIN users u ON u.username = 'zhaomin'
WHERE a.title = '高数期末冲刺：两周从挂科边缘到八十五分' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '按分值复习而不是按章节，这个顺序调整太关键了');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '是的，冷门章节花三天不如把定积分练熟', p.id, 1 FROM articles a JOIN users u ON u.username = 'wangqiang' JOIN comments p ON p.article_id = a.id AND p.content = '按分值复习而不是按章节，这个顺序调整太关键了'
WHERE a.title = '高数期末冲刺：两周从挂科边缘到八十五分' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '是的，冷门章节花三天不如把定积分练熟');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '休息刷短视频真的毁状态，亲测刷完更不想学了', 0, 1 FROM articles a JOIN users u ON u.username = 'lili'
WHERE a.title = '番茄工作法实测：专注力真的能练出来吗' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '休息刷短视频真的毁状态，亲测刷完更不想学了');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '手机放另一个房间这招狠，但确实有效', 0, 1 FROM articles a JOIN users u ON u.username = 'sunlei'
WHERE a.title = '番茄工作法实测：专注力真的能练出来吗' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '手机放另一个房间这招狠，但确实有效');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '先看骨架再精读，我读操作系统时就是这么干的，亲测有效', 0, 1 FROM articles a JOIN users u ON u.username = 'wuhao'
WHERE a.title = '如何读一本专业书：我的三遍阅读法' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '先看骨架再精读，我读操作系统时就是这么干的，亲测有效');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '能讲出来才算懂，这句话说到点子上了', 0, 1 FROM articles a JOIN users u ON u.username = 'zhangwei'
WHERE a.title = '如何读一本专业书：我的三遍阅读法' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '能讲出来才算懂，这句话说到点子上了');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '推免占比这个坑我差点踩了，目标学校统考只招五个人', 0, 1 FROM articles a JOIN users u ON u.username = 'chenjing'
WHERE a.title = '考研择校避坑指南：数据比感觉更重要' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '推免占比这个坑我差点踩了，目标学校统考只招五个人');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '对，一定要看统考名额，复试线再低也没用', p.id, 1 FROM articles a JOIN users u ON u.username = 'sunlei' JOIN comments p ON p.article_id = a.id AND p.content = '推免占比这个坑我差点踩了，目标学校统考只招五个人'
WHERE a.title = '考研择校避坑指南：数据比感觉更重要' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '对，一定要看统考名额，复试线再低也没用');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '折腾插件调配色那段笑死，我也干过这种事', 0, 1 FROM articles a JOIN users u ON u.username = 'liuyang'
WHERE a.title = '笔记软件大横评：手写和电子到底选哪个' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '折腾插件调配色那段笑死，我也干过这种事');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '混合制方案很实在，我现在也是平板加双链笔记', 0, 1 FROM articles a JOIN users u ON u.username = 'zhaomin'
WHERE a.title = '笔记软件大横评：手写和电子到底选哪个' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '混合制方案很实在，我现在也是平板加双链笔记');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '跨域和图片上传确实是新手两大坑，我也卡了好久', 0, 1 FROM articles a JOIN users u ON u.username = 'wuhao'
WHERE a.title = '从零搭建个人博客：Spring Boot加Vue全记录' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '跨域和图片上传确实是新手两大坑，我也卡了好久');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '走完上线全流程之后，对前后端协作的理解完全不一样了', p.id, 1 FROM articles a JOIN users u ON u.username = 'zhangwei' JOIN comments p ON p.article_id = a.id AND p.content = '跨域和图片上传确实是新手两大坑，我也卡了好久'
WHERE a.title = '从零搭建个人博客：Spring Boot加Vue全记录' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '走完上线全流程之后，对前后端协作的理解完全不一样了');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '隐式类型转换这个坑我踩过，查了半天才发现参数类型不对', 0, 1 FROM articles a JOIN users u ON u.username = 'liuyang'
WHERE a.title = 'MySQL索引失效的七种常见写法' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '隐式类型转换这个坑我踩过，查了半天才发现参数类型不对');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '执行计划真是好习惯，我们组现在代码评审必看', 0, 1 FROM articles a JOIN users u ON u.username = 'chenjing'
WHERE a.title = 'MySQL索引失效的七种常见写法' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '执行计划真是好习惯，我们组现在代码评审必看');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, 'esbuild快几十倍这个点讲得很清楚，收藏了', 0, 1 FROM articles a JOIN users u ON u.username = 'zhangwei'
WHERE a.title = '前端工程化入门：Vite为什么这么快' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = 'esbuild快几十倍这个点讲得很清楚，收藏了');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '迁移老项目确实要看插件兼容，我们组就卡在一个老插件上', p.id, 1 FROM articles a JOIN users u ON u.username = 'lili' JOIN comments p ON p.article_id = a.id AND p.content = 'esbuild快几十倍这个点讲得很清楚，收藏了'
WHERE a.title = '前端工程化入门：Vite为什么这么快' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '迁移老项目确实要看插件兼容，我们组就卡在一个老插件上');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '所有人往主分支提交，画面感太强了，我们组第一天就冲突了', 0, 1 FROM articles a JOIN users u ON u.username = 'sunlei'
WHERE a.title = 'Git协作规范：我们小组踩过的坑' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '所有人往主分支提交，画面感太强了，我们组第一天就冲突了');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '分支命名带姓名这个小技巧能省很多沟通成本', 0, 1 FROM articles a JOIN users u ON u.username = 'wuhao'
WHERE a.title = 'Git协作规范：我们小组踩过的坑' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '分支命名带姓名这个小技巧能省很多沟通成本');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '奶茶店的例子太形象了，面试就这么讲肯定加分', 0, 1 FROM articles a JOIN users u ON u.username = 'wangqiang'
WHERE a.title = 'Redis缓存穿透、击穿、雪崩一次讲清' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '奶茶店的例子太形象了，面试就这么讲肯定加分');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '布隆过滤器那块可以再展开讲讲，面试官很爱追问', p.id, 1 FROM articles a JOIN users u ON u.username = 'liuyang' JOIN comments p ON p.article_id = a.id AND p.content = '奶茶店的例子太形象了，面试就这么讲肯定加分'
WHERE a.title = 'Redis缓存穿透、击穿、雪崩一次讲清' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '布隆过滤器那块可以再展开讲讲，面试官很爱追问');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '傍晚图书馆台阶的剪影我拍过，真的出片', 0, 1 FROM articles a JOIN users u ON u.username = 'zhaomin'
WHERE a.title = '校园摄影入门：手机也能拍出大片感' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '傍晚图书馆台阶的剪影我拍过，真的出片');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '黄金时段的光线确实怎么拍都好看，强烈推荐', 0, 1 FROM articles a JOIN users u ON u.username = 'chenjing'
WHERE a.title = '校园摄影入门：手机也能拍出大片感' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '黄金时段的光线确实怎么拍都好看，强烈推荐');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '湖边骑行那条路线我走过，晚霞绝美，就是回来有点累', 0, 1 FROM articles a JOIN users u ON u.username = 'sunlei'
WHERE a.title = '周末去哪儿：学校周边三条宝藏路线' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '湖边骑行那条路线我走过，晚霞绝美，就是回来有点累');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '老街的豆腐脑是哪家，求具体位置', 0, 1 FROM articles a JOIN users u ON u.username = 'lili'
WHERE a.title = '周末去哪儿：学校周边三条宝藏路线' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '老街的豆腐脑是哪家，求具体位置');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '久石让写代码确实静心，我循环的是天空之城', 0, 1 FROM articles a JOIN users u ON u.username = 'zhangwei'
WHERE a.title = '宿舍歌单分享：写代码时我循环的十首歌' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '久石让写代码确实静心，我循环的是天空之城');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '专注力锚点这个说法有意思，我也要固定一个歌单', p.id, 1 FROM articles a JOIN users u ON u.username = 'wuhao' JOIN comments p ON p.article_id = a.id AND p.content = '久石让写代码确实静心，我循环的是天空之城'
WHERE a.title = '宿舍歌单分享：写代码时我循环的十首歌' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '专注力锚点这个说法有意思，我也要固定一个歌单');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '楚门的世界在短视频时代看，细思极恐', 0, 1 FROM articles a JOIN users u ON u.username = 'liuyang'
WHERE a.title = '经典电影补课清单：这五部值得二刷' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '楚门的世界在短视频时代看，细思极恐');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '千与千寻我刷了四遍，每次都有新感动', 0, 1 FROM articles a JOIN users u ON u.username = 'chenjing'
WHERE a.title = '经典电影补课清单：这五部值得二刷' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '千与千寻我刷了四遍，每次都有新感动');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '主动捡球这点太真实了，态度好的人大家都愿意带', 0, 1 FROM articles a JOIN users u ON u.username = 'wangqiang'
WHERE a.title = '羽毛球场约球指南：新手如何融入球局' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '主动捡球这点太真实了，态度好的人大家都愿意带');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '新手场双打压力小很多，推荐社恐同学从那里开始', p.id, 1 FROM articles a JOIN users u ON u.username = 'sunlei' JOIN comments p ON p.article_id = a.id AND p.content = '主动捡球这点太真实了，态度好的人大家都愿意带'
WHERE a.title = '羽毛球场约球指南：新手如何融入球局' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '新手场双打压力小很多，推荐社恐同学从那里开始');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '这家我吃过，泡菜真的绝，老板娘人特别好', 0, 1 FROM articles a JOIN users u ON u.username = 'lili'
WHERE a.title = '探店记录：校门口那家开了十年的面馆' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '这家我吃过，泡菜真的绝，老板娘人特别好');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '免费加面这点太暖了，期末周就靠它续命', 0, 1 FROM articles a JOIN users u ON u.username = 'zhaomin'
WHERE a.title = '探店记录：校门口那家开了十年的面馆' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '免费加面这点太暖了，期末周就靠它续命');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '提前批免笔试这个信息太重要了，差点就错过了', 0, 1 FROM articles a JOIN users u ON u.username = 'wuhao'
WHERE a.title = '秋招时间线全梳理：大三暑假就要开始准备' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '提前批免笔试这个信息太重要了，差点就错过了');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '投递台账一定要建，我去年就错过了一场笔试', p.id, 1 FROM articles a JOIN users u ON u.username = 'zhaomin' JOIN comments p ON p.article_id = a.id AND p.content = '提前批免笔试这个信息太重要了，差点就错过了'
WHERE a.title = '秋招时间线全梳理：大三暑假就要开始准备' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '投递台账一定要建，我去年就错过了一场笔试');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '结果量化这条最有用，我改完之后邀约明显变多了', 0, 1 FROM articles a JOIN users u ON u.username = 'sunlei'
WHERE a.title = '简历改了八版后，我总结的五个原则' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '结果量化这条最有用，我改完之后邀约明显变多了');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '一页纸原则也重要，HR真的没时间看第二页', p.id, 1 FROM articles a JOIN users u ON u.username = 'chenjing' JOIN comments p ON p.article_id = a.id AND p.content = '结果量化这条最有用，我改完之后邀约明显变多了'
WHERE a.title = '简历改了八版后，我总结的五个原则' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '一页纸原则也重要，HR真的没时间看第二页');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, 'HashMap连环问太可怕了，理解设计动机确实是关键', 0, 1 FROM articles a JOIN users u ON u.username = 'liuyang'
WHERE a.title = 'Java后端面试高频题：集合与并发篇' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = 'HashMap连环问太可怕了，理解设计动机确实是关键');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '自己实现简易版这个建议好，写过一遍记得特别牢', 0, 1 FROM articles a JOIN users u ON u.username = 'wangqiang'
WHERE a.title = 'Java后端面试高频题：集合与并发篇' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '自己实现简易版这个建议好，写过一遍记得特别牢');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '内推回复率确实高，我的实习就是学姐内推的', 0, 1 FROM articles a JOIN users u ON u.username = 'chenjing'
WHERE a.title = '实习投递复盘：投了六十家之后的心得' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '内推回复率确实高，我的实习就是学姐内推的');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '精选投递比海投有效，这是我最大的教训', p.id, 1 FROM articles a JOIN users u ON u.username = 'liuyang' JOIN comments p ON p.article_id = a.id AND p.content = '内推回复率确实高，我的实习就是学姐内推的'
WHERE a.title = '实习投递复盘：投了六十家之后的心得' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '精选投递比海投有效，这是我最大的教训');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '主动cue没说话的同学，这个细节面试官真的会记下来', 0, 1 FROM articles a JOIN users u ON u.username = 'zhaomin'
WHERE a.title = '群面无领导小组讨论，到底在考察什么' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '主动cue没说话的同学，这个细节面试官真的会记下来');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '内耗的组全军覆没太真实了，团队产出才是王道', 0, 1 FROM articles a JOIN users u ON u.username = 'wuhao'
WHERE a.title = '群面无领导小组讨论，到底在考察什么' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '内耗的组全军覆没太真实了，团队产出才是王道');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '五险一金缴纳基数这个很多人忽略，问清楚太重要了', 0, 1 FROM articles a JOIN users u ON u.username = 'lili'
WHERE a.title = '拿到offer之后：签三方前要确认的细节' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '五险一金缴纳基数这个很多人忽略，问清楚太重要了');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '口头承诺落到书面，这条我签约时就用上了', p.id, 1 FROM articles a JOIN users u ON u.username = 'sunlei' JOIN comments p ON p.article_id = a.id AND p.content = '五险一金缴纳基数这个很多人忽略，问清楚太重要了'
WHERE a.title = '拿到offer之后：签三方前要确认的细节' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '口头承诺落到书面，这条我签约时就用上了');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '学长写得真好，大一新生看完对大学生活更期待了', 0, 1 FROM articles a JOIN users u ON u.username = 'chenjing'
WHERE a.title = '我的大学生活' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '学长写得真好，大一新生看完对大学生活更期待了');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '欢迎来到大学，四年很快，珍惜每一天', p.id, 1 FROM articles a JOIN users u ON u.username = 'zhangwei' JOIN comments p ON p.article_id = a.id AND p.content = '学长写得真好，大一新生看完对大学生活更期待了'
WHERE a.title = '我的大学生活' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '欢迎来到大学，四年很快，珍惜每一天');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, 'Composition API刚开始不习惯，用熟了就回不去了', 0, 1 FROM articles a JOIN users u ON u.username = 'wuhao'
WHERE a.title = 'Vue3学习笔记' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = 'Composition API刚开始不习惯，用熟了就回不去了');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '响应式原理那块我后面会再写一篇详细拆解', p.id, 1 FROM articles a JOIN users u ON u.username = 'lili' JOIN comments p ON p.article_id = a.id AND p.content = 'Composition API刚开始不习惯，用熟了就回不去了'
WHERE a.title = 'Vue3学习笔记' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '响应式原理那块我后面会再写一篇详细拆解');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '跟着教程搭了第一个项目，成就感拉满', 0, 1 FROM articles a JOIN users u ON u.username = 'sunlei'
WHERE a.title = 'Java后端开发入门' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '跟着教程搭了第一个项目，成就感拉满');
INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, 'Spring Boot的自动配置确实省了好多事', 0, 1 FROM articles a JOIN users u ON u.username = 'wangqiang'
WHERE a.title = 'Java后端开发入门' AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = 'Spring Boot的自动配置确实省了好多事');

-- 种子文章 comment_count 与实际评论数同步（幂等，重复启动结果一致）
UPDATE articles a SET a.comment_count = (SELECT COUNT(*) FROM comments c WHERE c.article_id = a.id) WHERE a.title IN ('宿舍改造记：把四人间住出幸福感', '食堂窗口测评：这五家我能连吃一个月', '加入社团一年后，我收获了什么', '校园夜跑打卡三十天，身体发生了什么变化', '图书馆占座那些事：我的自习室生存指南', '毕业季倒计时：和室友的最后一百天', '考研数学二轮复习：错题本到底怎么用', '英语四六级听力精听法，亲测有效', '高数期末冲刺：两周从挂科边缘到八十五分', '番茄工作法实测：专注力真的能练出来吗', '如何读一本专业书：我的三遍阅读法', '考研择校避坑指南：数据比感觉更重要', '笔记软件大横评：手写和电子到底选哪个', '从零搭建个人博客：Spring Boot加Vue全记录', 'MySQL索引失效的七种常见写法', '前端工程化入门：Vite为什么这么快', 'Git协作规范：我们小组踩过的坑', 'Redis缓存穿透、击穿、雪崩一次讲清', '校园摄影入门：手机也能拍出大片感', '周末去哪儿：学校周边三条宝藏路线', '宿舍歌单分享：写代码时我循环的十首歌', '经典电影补课清单：这五部值得二刷', '羽毛球场约球指南：新手如何融入球局', '探店记录：校门口那家开了十年的面馆', '秋招时间线全梳理：大三暑假就要开始准备', '简历改了八版后，我总结的五个原则', 'Java后端面试高频题：集合与并发篇', '实习投递复盘：投了六十家之后的心得', '群面无领导小组讨论，到底在考察什么', '拿到offer之后：签三方前要确认的细节', '我的大学生活', 'Vue3学习笔记', 'Java后端开发入门');

-- 关注关系：按 username 子查询，INSERT IGNORE 幂等
INSERT IGNORE INTO follows (user_id, follow_id) SELECT u1.id, u2.id FROM users u1 JOIN users u2 ON u2.username = 'zhangwei' WHERE u1.username = 'wangqiang';
INSERT IGNORE INTO follows (user_id, follow_id) SELECT u1.id, u2.id FROM users u1 JOIN users u2 ON u2.username = 'lili' WHERE u1.username = 'wangqiang';
INSERT IGNORE INTO follows (user_id, follow_id) SELECT u1.id, u2.id FROM users u1 JOIN users u2 ON u2.username = 'lili' WHERE u1.username = 'chenjing';
INSERT IGNORE INTO follows (user_id, follow_id) SELECT u1.id, u2.id FROM users u1 JOIN users u2 ON u2.username = 'zhaomin' WHERE u1.username = 'chenjing';
INSERT IGNORE INTO follows (user_id, follow_id) SELECT u1.id, u2.id FROM users u1 JOIN users u2 ON u2.username = 'zhangwei' WHERE u1.username = 'liuyang';
INSERT IGNORE INTO follows (user_id, follow_id) SELECT u1.id, u2.id FROM users u1 JOIN users u2 ON u2.username = 'wuhao' WHERE u1.username = 'liuyang';
INSERT IGNORE INTO follows (user_id, follow_id) SELECT u1.id, u2.id FROM users u1 JOIN users u2 ON u2.username = 'chenjing' WHERE u1.username = 'zhaomin';
INSERT IGNORE INTO follows (user_id, follow_id) SELECT u1.id, u2.id FROM users u1 JOIN users u2 ON u2.username = 'admin' WHERE u1.username = 'zhaomin';
INSERT IGNORE INTO follows (user_id, follow_id) SELECT u1.id, u2.id FROM users u1 JOIN users u2 ON u2.username = 'wangqiang' WHERE u1.username = 'sunlei';
INSERT IGNORE INTO follows (user_id, follow_id) SELECT u1.id, u2.id FROM users u1 JOIN users u2 ON u2.username = 'zhangwei' WHERE u1.username = 'sunlei';
INSERT IGNORE INTO follows (user_id, follow_id) SELECT u1.id, u2.id FROM users u1 JOIN users u2 ON u2.username = 'liuyang' WHERE u1.username = 'wuhao';
INSERT IGNORE INTO follows (user_id, follow_id) SELECT u1.id, u2.id FROM users u1 JOIN users u2 ON u2.username = 'lili' WHERE u1.username = 'wuhao';
INSERT IGNORE INTO follows (user_id, follow_id) SELECT u1.id, u2.id FROM users u1 JOIN users u2 ON u2.username = 'chenjing' WHERE u1.username = 'zhangwei';
INSERT IGNORE INTO follows (user_id, follow_id) SELECT u1.id, u2.id FROM users u1 JOIN users u2 ON u2.username = 'zhaomin' WHERE u1.username = 'lili';

-- 补分类视频：学习心得/求职招聘（开放素材，url 唯一键 INSERT IGNORE 幂等；
-- 源已用 curl Range 实测返回 206：archive.org Prelinger 公共领域影片、W3C 示例）
INSERT IGNORE INTO videos (title, description, url, embed_url, source_type, cover_gradient, category_id, author_id, duration, is_short, view_count, like_count, favorite_count, comment_count, share_count, status)
SELECT '学习赏析：扩充词汇量 Build Your Vocabulary', 'archive.org Prelinger 公共领域教育影片：经典的英语词汇学习短片，适合英语学习与影视赏析，片长约十分钟。', 'https://archive.org/download/0158_Build_Your_Vocabulary_00_11_46_00/0158_Build_Your_Vocabulary_00_11_46_00_512kb.mp4', 'https://archive.org/download/0158_Build_Your_Vocabulary_00_11_46_00/0158_Build_Your_Vocabulary_00_11_46_00_512kb.mp4', 'mp4', 'linear-gradient(135deg, #11998e 0%, #38ef7d 100%)', (SELECT id FROM categories WHERE name = '学习心得'), (SELECT id FROM users WHERE username = 'chenjing'), '10:41', 0, 286, 41, 9, 0, 2, 1;
INSERT IGNORE INTO video_tags (video_id, tag_id) SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('视频', '学习', '读书') WHERE v.url = 'https://archive.org/download/0158_Build_Your_Vocabulary_00_11_46_00/0158_Build_Your_Vocabulary_00_11_46_00_512kb.mp4';
INSERT IGNORE INTO videos (title, description, url, embed_url, source_type, cover_gradient, category_id, author_id, duration, is_short, view_count, like_count, favorite_count, comment_count, share_count, status)
SELECT '前端学习示例：W3C HTML5 视频示例', 'W3C 官方 HTML5 视频示例文件（movie_300），前端课程讲解 video 标签与媒体播放时的经典演示素材。', 'https://media.w3.org/2010/05/video/movie_300.mp4', 'https://media.w3.org/2010/05/video/movie_300.mp4', 'mp4', 'linear-gradient(135deg, #fc4a1a 0%, #f7b733 100%)', (SELECT id FROM categories WHERE name = '学习心得'), (SELECT id FROM users WHERE username = 'wuhao'), '', 1, 198, 27, 6, 0, 1, 1;
INSERT IGNORE INTO video_tags (video_id, tag_id) SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('视频', '学习', '前端') WHERE v.url = 'https://media.w3.org/2010/05/video/movie_300.mp4';
INSERT IGNORE INTO videos (title, description, url, embed_url, source_type, cover_gradient, category_id, author_id, duration, is_short, view_count, like_count, favorite_count, comment_count, share_count, status)
SELECT '职业启蒙：以销售为职业 Selling as a Career', 'archive.org Prelinger 公共领域影片：上世纪的职业指导短片，讲述销售职业的日常与素养，适合求职季了解职业规划的历史视角。', 'https://archive.org/download/selling_as_a_career/selling_as_a_career_512kb.mp4', 'https://archive.org/download/selling_as_a_career/selling_as_a_career_512kb.mp4', 'mp4', 'linear-gradient(135deg, #232526 0%, #414345 100%)', (SELECT id FROM categories WHERE name = '求职招聘'), (SELECT id FROM users WHERE username = 'zhaomin'), '10:33', 0, 164, 22, 5, 0, 1, 1;
INSERT IGNORE INTO video_tags (video_id, tag_id) SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('视频', '实习', '面试') WHERE v.url = 'https://archive.org/download/selling_as_a_career/selling_as_a_career_512kb.mp4';

-- ================= v2.5.0 数据修正（幂等） =================
-- 1) 视频时长角标补齐：以下时长经 ffprobe 实测素材文件（2026-12-24）：
--    flower.mp4 5.06s / bunny trailer 33.00s / sintel trailer 52.21s / movie_300 300.14s。
--    仅补空时长，不覆盖已有值。
UPDATE videos SET duration = '00:05' WHERE url = 'https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4' AND (duration IS NULL OR duration = '');
UPDATE videos SET duration = '00:33' WHERE url = 'https://media.w3.org/2010/05/bunny/trailer.mp4' AND (duration IS NULL OR duration = '');
UPDATE videos SET duration = '00:52' WHERE url = 'https://media.w3.org/2010/05/sintel/trailer.mp4' AND (duration IS NULL OR duration = '');
UPDATE videos SET duration = '05:00' WHERE url = 'https://media.w3.org/2010/05/video/movie_300.mp4' AND (duration IS NULL OR duration = '');

-- 2) 无关标签修正（水母/花开/辛特尔短视频）：删错误关联、补正确关联，均按 url+标签名匹配、幂等。
--    只动这三条种子视频的指定标签名，不影响用户自加的其他标签。
DELETE vt FROM video_tags vt JOIN videos v ON v.id = vt.video_id JOIN tags t ON t.id = vt.tag_id
WHERE v.url = 'https://test-videos.co.uk/vids/jellyfish/mp4/h264/720/Jellyfish_720_10s_1MB.mp4' AND t.name IN ('运动', '音乐');
INSERT IGNORE INTO video_tags (video_id, tag_id) SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('短视频', '摄影', '旅行')
WHERE v.url = 'https://test-videos.co.uk/vids/jellyfish/mp4/h264/720/Jellyfish_720_10s_1MB.mp4';
DELETE vt FROM video_tags vt JOIN videos v ON v.id = vt.video_id JOIN tags t ON t.id = vt.tag_id
WHERE v.url = 'https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4' AND t.name IN ('运动');
INSERT IGNORE INTO video_tags (video_id, tag_id) SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('短视频', '摄影', '校园日常')
WHERE v.url = 'https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4';
DELETE vt FROM video_tags vt JOIN videos v ON v.id = vt.video_id JOIN tags t ON t.id = vt.tag_id
WHERE v.url = 'https://media.w3.org/2010/05/sintel/trailer.mp4' AND t.name IN ('美食', '校园日常');
INSERT IGNORE INTO video_tags (video_id, tag_id) SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('短视频', '电影')
WHERE v.url = 'https://media.w3.org/2010/05/sintel/trailer.mp4';

-- 3) 种子文章发布时间分散：此前种子同日批量入库导致时间整齐划一。
--    仅限下列种子标题（用户文章绝不触碰），按标题 CRC32 确定性错开到
--    2026-10-20 起 62 天内、8:00-21:59 之间；重复执行结果不变（幂等）。
UPDATE articles
SET created_at = TIMESTAMP(
      DATE_ADD('2026-10-20', INTERVAL (CRC32(title) % 62) DAY),
      MAKETIME(8 + (CRC32(title) % 14), CRC32(CONCAT(title, 'm')) % 60, CRC32(CONCAT(title, 's')) % 60))
WHERE title IN (
  '我的大学生活',
  'Vue3学习笔记',
  'Java后端开发入门',
  '宿舍改造记：把四人间住出幸福感',
  '食堂窗口测评：这五家我能连吃一个月',
  '加入社团一年后，我收获了什么',
  '校园夜跑打卡三十天，身体发生了什么变化',
  '图书馆占座那些事：我的自习室生存指南',
  '毕业季倒计时：和室友的最后一百天',
  '考研数学二轮复习：错题本到底怎么用',
  '英语四六级听力精听法，亲测有效',
  '高数期末冲刺：两周从挂科边缘到八十五分',
  '番茄工作法实测：专注力真的能练出来吗',
  '如何读一本专业书：我的三遍阅读法',
  '考研择校避坑指南：数据比感觉更重要',
  '笔记软件大横评：手写和电子到底选哪个',
  '从零搭建个人博客：Spring Boot加Vue全记录',
  'MySQL索引失效的七种常见写法',
  '前端工程化入门：Vite为什么这么快',
  'Git协作规范：我们小组踩过的坑',
  'Redis缓存穿透、击穿、雪崩一次讲清',
  '校园摄影入门：手机也能拍出大片感',
  '周末去哪儿：学校周边三条宝藏路线',
  '宿舍歌单分享：写代码时我循环的十首歌',
  '经典电影补课清单：这五部值得二刷',
  '羽毛球场约球指南：新手如何融入球局',
  '探店记录：校门口那家开了十年的面馆',
  '秋招时间线全梳理：大三暑假就要开始准备',
  '简历改了八版后，我总结的五个原则',
  'Java后端面试高频题：集合与并发篇',
  '实习投递复盘：投了六十家之后的心得',
  '群面无领导小组讨论，到底在考察什么',
  '拿到offer之后：签三方前要确认的细节'
);

-- ================= v3.0.0 有趣内容增量（幂等，线上生效方式见下） =================
-- data.sql 由 spring.sql.init.mode=always 在后端每次启动时执行，全部语句按
-- 标题/URL 判重（WHERE NOT EXISTS / INSERT IGNORE），已部署数据库在后端
-- 重新部署或重启后自动增量插入新文章/视频，重复启动不重复、不覆盖用户数据。
INSERT IGNORE INTO tags (name, color, status) VALUES
('校园猫', '#111110', 1), ('冷知识', '#5a7d00', 1), ('测评', '#0f766e', 1),
('滑板', '#c2410c', 1), ('咖啡', '#a16207', 1), ('早八', '#be185d', 1);


INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status, created_at)
SELECT '校园猫图鉴：图书馆门口那只奶牛猫的一天', '<p>图书馆门口的奶牛猫大概是全校知名度最高的居民。早上八点，它准时出现在台阶东侧那块被太阳晒热的石板上，眯着眼，把前爪揣进怀里，谁路过都要多看它两眼。</p><p>中午十一点半，它会慢悠悠地穿过广场去食堂后门。食堂阿姨说它不讨食，就是来看看今天的菜单，顺便接受同学们的围观。有人给它起了三个名字，它一个都不认，叫哪个都不理。</p><p>傍晚是它最忙的时候：蹲在图书馆正门台阶上，像个值班的保安，看一波波人进进出出。偶尔有同学蹲下来摸它，它就把下巴抬起来，享受得理直气壮。</p><p>我们宿舍给它建了个观察记录，连续记了两周，发现它的作息比我们任何人都规律。期末周大家熬夜复习，它照常九点睡觉——这大概就是校园生活的最高境界：忙你的，我晒我的。</p>', '它上午晒太阳、中午巡逻食堂、傍晚蹲在图书馆台阶上看人来人往——跟拍了它一整天。',
  (SELECT id FROM categories WHERE name = '校园生活'),
  (SELECT id FROM users WHERE username = 'lili'),
  '/covers/articles/campus-cat.jpg', 1480, 186, 0, 1, DATE_SUB(NOW(), INTERVAL 1 DAY)
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '校园猫图鉴：图书馆门口那只奶牛猫的一天');
INSERT IGNORE INTO article_tags (article_id, tag_id)
SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('校园猫', '校园日常') WHERE a.title = '校园猫图鉴：图书馆门口那只奶牛猫的一天';

INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status, created_at)
SELECT '食堂阿姨的手抖不抖？我数了三十次打菜', '<p>“阿姨手抖”是食堂传说里最经久不衰的一条。我决定认真验证一下：连续三天午饭，在同一个窗口记录三十次打菜，数勺子进盘子的次数和最后落下的肉块数。</p><p>数据说话：红烧肉平均每勺落下四到五块，抖动主要发生在勺子离开餐盘的那一下——那是把多余汤汁甩掉的标准动作，肉基本没掉。真正容易“缩水”的是带骨头的菜，块头大、容易滑。</p><p>有意思的是，排队人少的时候阿姨还会主动多给半勺，笑着说“小伙子多吃点，下午还有课吧”。人多的时候动作快，看着像抖，其实是赶时间。</p><p>结论：手不抖，传说破灭。倒是我连吃三天红烧肉，体重秤先抖了。</p>', '带着计数器去食堂蹲了三天，结论是：抖不抖取决于菜，不取决于人。',
  (SELECT id FROM categories WHERE name = '校园生活'),
  (SELECT id FROM users WHERE username = 'zhangwei'),
  '/covers/articles/canteen-serving.jpg', 1320, 154, 0, 1, DATE_SUB(NOW(), INTERVAL 2 DAY)
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '食堂阿姨的手抖不抖？我数了三十次打菜');
INSERT IGNORE INTO article_tags (article_id, tag_id)
SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('测评', '美食') WHERE a.title = '食堂阿姨的手抖不抖？我数了三十次打菜';

INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status, created_at)
SELECT '为什么下课铃一响，大家都往同一个方向跑', '<p>每节大课结束，教学楼门口都会上演同一幕：几百号人同时涌出，自动分成几股，朝食堂、宿舍、图书馆三个方向流动，几乎没人逆行。我蹲在二楼窗口观察了一周，试着总结这套“校园流体力学”。</p><p>第一股是食堂流，速度最快，因为十一点四十的窗口不用排队，十二点就要排二十分钟。第二股是宿舍流，步伐从容，他们赶的是午睡。第三股是图书馆流，人最少，但方向最坚定——他们占的是下午的座位。</p><p>最神奇的是分流点：广场中央那棵大树下，三股人流交叉却很少相撞。大家会下意识靠右、提前变道、给抱着书的人让出半个身位。这套默契没人教过，全是被人群“训练”出来的。</p><p>所以下课往同一个方向跑，不是谁在带头，是每个人的时间表在同一秒钟响了。校园的秩序感，就藏在这种不约而同里。</p>', '不是食堂的召唤，是一套运行了几十年的校园流体力学。',
  (SELECT id FROM categories WHERE name = '校园生活'),
  (SELECT id FROM users WHERE username = 'chenjing'),
  '/covers/articles/after-class.jpg', 1190, 132, 0, 1, DATE_SUB(NOW(), INTERVAL 3 DAY)
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '为什么下课铃一响，大家都往同一个方向跑');
INSERT IGNORE INTO article_tags (article_id, tag_id)
SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('冷知识', '校园日常') WHERE a.title = '为什么下课铃一响，大家都往同一个方向跑';

INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status, created_at)
SELECT '宿舍小冰箱测评：四个人如何分一格冷冻层', '<p>宿舍合买小冰箱的第一天晚上，我们就因为冷冻层放谁的雪糕吵了一架。后来开了个十分钟的会，定下三条规矩，用了一个学期，冰箱再没出过乱子。</p><p>第一条：分区。用记号笔在隔板上画好四格，一人一格，越界要请奶茶。第二条：轮值清理，每周日晚轮流检查，过期食品直接处理，不用征求意见——这是最难达成共识的一条，但执行后大家都说好。</p><p>第三条：公共区。冰箱门上那一层是公共的，放大家一起买的饮料和水果，谁喝谁补。这一条意外地让宿舍关系变好了，因为总有人记得补货。</p><p>测评结论：冰箱本身没什么好测的，制冷够用、噪音不大。真正需要测评的是合住规则——规矩立在前面，雪糕就不会成为战争导火索。</p>', '买冰箱之前先开会：分区、轮值、过期清理，三条规矩救了我们宿舍的友情。',
  (SELECT id FROM categories WHERE name = '娱乐休闲'),
  (SELECT id FROM users WHERE username = 'wangqiang'),
  '/covers/articles/dorm-fridge.jpg', 1040, 118, 0, 1, DATE_SUB(NOW(), INTERVAL 4 DAY)
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '宿舍小冰箱测评：四个人如何分一格冷冻层');
INSERT IGNORE INTO article_tags (article_id, tag_id)
SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('测评', '校园日常') WHERE a.title = '宿舍小冰箱测评：四个人如何分一格冷冻层';

INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status, created_at)
SELECT '早八生存指南：提前十分钟真的能改变一天吗', '<p>早八课最痛苦的不是起床，是那种一路狂奔、踩着铃声冲进教室的狼狈。我做了一个实验：连续两周提前十分钟到教室，记录每天的状态。</p><p>第一周很难熬，闹钟要再提前，食堂只能买包子。但到教室后能慢慢吃完早饭、翻一遍上节课笔记，老师开口时脑子已经转起来了，不再是前二十分钟全在回神。</p><p>第二周开始有意外收获：固定的座位、和同桌多聊了几句、课后不用补笔记。最明显的是中午不再困得睁不开眼——因为早上没有用狂奔把心率拉满，整个人节奏稳了。</p><p>提前十分钟不会让你爱上早八，但它把“被一天追着跑”变成了“我先到一步”。这个实验我打算坚持到期末。</p>', '连续两周七点五十到教室，我记录了身体和心情的变化。',
  (SELECT id FROM categories WHERE name = '学习心得'),
  (SELECT id FROM users WHERE username = 'zhaomin'),
  '/covers/articles/early-class.jpg', 980, 121, 0, 1, DATE_SUB(NOW(), INTERVAL 5 DAY)
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '早八生存指南：提前十分钟真的能改变一天吗');
INSERT IGNORE INTO article_tags (article_id, tag_id)
SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('早八', '学习') WHERE a.title = '早八生存指南：提前十分钟真的能改变一天吗';

INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status, created_at)
SELECT '校园冷知识：图书馆的书为什么总少一本', '<p>每次查馆藏都显示“在馆”，走到书架前却找不到——这是图书馆最经典的悬案。我问了勤工俭学的同学，又看了借阅规则，总算拼出了真相。</p><p>第一种情况：书被拿去看了，但还没借。有人在书架间翻完就随手塞回了别的位置，一本书错位，等于在整个楼层里隐身。第二种：刚还的书在还书车上，系统已经更新，人还没上架，中间有几小时的时差。</p><p>第三种最有意思：热门教材会被人藏在书架深处或者别的楼层，留着自己下次来“偶遇”。管理员说每学期整理书架，都能从角落里“考古”出一批这样的书。</p><p>所以找不到书时，先去还书车和相邻书架看看，再问服务台。图书馆的书很少真的丢，它们只是暂时在别处流浪。</p>', '查了借阅记录才发现，热门书的“失踪”大多有迹可循。',
  (SELECT id FROM categories WHERE name = '学习心得'),
  (SELECT id FROM users WHERE username = 'liuyang'),
  '/covers/articles/library-mystery.jpg', 910, 104, 0, 1, DATE_SUB(NOW(), INTERVAL 6 DAY)
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '校园冷知识：图书馆的书为什么总少一本');
INSERT IGNORE INTO article_tags (article_id, tag_id)
SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('冷知识', '读书') WHERE a.title = '校园冷知识：图书馆的书为什么总少一本';

INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status, created_at)
SELECT '滑板新手第一周：摔了七次后我学会了荡板', '<p>买滑板之前我看了二十个教学视频，觉得自己天赋异禀。第一天上板，十秒钟摔了两次，视频里没说地面这么硬。</p><p>第二天我把护具买齐了，换到体育馆后面的空地练。教练学长说新手只练三件事：站稳、滑行、刹车。他说荡板（pumping）是靠身体扭动给板子加速，不用脚蹬，看起来帅，练起来像在扭秧歌。</p><p>摔到第七次的时候，我突然找到了节奏：膝盖微弯、重心压低、肩膀带转。板子自己往前窜的那一刻，风从耳边过去，值了。</p><p>给想入坑的同学三条建议：护具别省钱，空地别去人多的广场，第一周别想着动作——能稳稳滑行和停下，你就已经超过大多数放弃的人了。</p>', '护具买齐、找块空地、接受摔跤——新手入门的全部秘诀都在这儿了。',
  (SELECT id FROM categories WHERE name = '娱乐休闲'),
  (SELECT id FROM users WHERE username = 'sunlei'),
  '/covers/articles/skateboard-week.jpg', 860, 99, 0, 1, DATE_SUB(NOW(), INTERVAL 7 DAY)
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '滑板新手第一周：摔了七次后我学会了荡板');
INSERT IGNORE INTO article_tags (article_id, tag_id)
SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('滑板', '运动') WHERE a.title = '滑板新手第一周：摔了七次后我学会了荡板';

INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status, created_at)
SELECT '咖啡拉花翻车实录：从爱心到抽象派', '<p>买了手冲壶和奶泡器之后，我立志要在宿舍拉出爱心。第一杯：奶泡太厚，倒下去是一坨云。第二杯：奶太稀，直接沉底，咖啡表面风平浪静，什么都没发生。</p><p>查了教程才知道，奶温要控制在六十度左右，奶泡要像湿油漆一样有光泽。宿舍没有温度计，我就用手摸壶身，烫手但能忍住三秒，就是差不多了。</p><p>第十杯的时候，爱心终于出现了——虽然歪向一边，像一颗被风吹斜的心。室友拍照发了朋友圈，配文“抽象派咖啡师”。现在宿舍咖啡角成了晚自习后的固定节目，一杯五块钱，比奶茶便宜，还附带拉花表演。</p><p>拉花教会我的事：手艺活没有捷径，但翻车的过程本身就很好喝。</p>', '宿舍咖啡角开张一个月，我的拉花从爱心进化成了现代艺术。',
  (SELECT id FROM categories WHERE name = '娱乐休闲'),
  (SELECT id FROM users WHERE username = 'lili'),
  '/covers/articles/latte-fail.jpg', 790, 92, 0, 1, DATE_SUB(NOW(), INTERVAL 8 DAY)
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '咖啡拉花翻车实录：从爱心到抽象派');
INSERT IGNORE INTO article_tags (article_id, tag_id)
SELECT a.id, t.id FROM articles a JOIN tags t ON t.name IN ('咖啡', '美食') WHERE a.title = '咖啡拉花翻车实录：从爱心到抽象派';

INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '它叫警长，我们社团给它建了档案，疫苗都打过了。', 0, 1 FROM articles a JOIN users u ON u.username = 'zhangwei'
WHERE a.title = '校园猫图鉴：图书馆门口那只奶牛猫的一天'
  AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '它叫警长，我们社团给它建了档案，疫苗都打过了。');

INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '傍晚蹲台阶那个画面太真实了，我每天路过都跟它打招呼。', 0, 1 FROM articles a JOIN users u ON u.username = 'sunlei'
WHERE a.title = '校园猫图鉴：图书馆门口那只奶牛猫的一天'
  AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '傍晚蹲台阶那个画面太真实了，我每天路过都跟它打招呼。');

INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '数据党狂喜。补充一个变量：下雨天阿姨给得更多。', 0, 1 FROM articles a JOIN users u ON u.username = 'lili'
WHERE a.title = '食堂阿姨的手抖不抖？我数了三十次打菜'
  AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '数据党狂喜。补充一个变量：下雨天阿姨给得更多。');

INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '图书馆流本人表示：占座靠的是信念。', 0, 1 FROM articles a JOIN users u ON u.username = 'wangqiang'
WHERE a.title = '为什么下课铃一响，大家都往同一个方向跑'
  AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '图书馆流本人表示：占座靠的是信念。');

INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '试了一周，确实不困了，就是包子吃腻了。', 0, 1 FROM articles a JOIN users u ON u.username = 'chenjing'
WHERE a.title = '早八生存指南：提前十分钟真的能改变一天吗'
  AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '试了一周，确实不困了，就是包子吃腻了。');

INSERT INTO comments (article_id, user_id, content, parent_id, status)
SELECT a.id, u.id, '体育馆后面那块空地我也在练，下次一起！', 0, 1 FROM articles a JOIN users u ON u.username = 'liuyang'
WHERE a.title = '滑板新手第一周：摔了七次后我学会了荡板'
  AND NOT EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.content = '体育馆后面那块空地我也在练，下次一起！');

UPDATE articles a SET a.comment_count = (SELECT COUNT(*) FROM comments c WHERE c.article_id = a.id)
WHERE a.title IN ('校园猫图鉴：图书馆门口那只奶牛猫的一天', '食堂阿姨的手抖不抖？我数了三十次打菜', '为什么下课铃一响，大家都往同一个方向跑', '宿舍小冰箱测评：四个人如何分一格冷冻层', '早八生存指南：提前十分钟真的能改变一天吗', '校园冷知识：图书馆的书为什么总少一本', '滑板新手第一周：摔了七次后我学会了荡板', '咖啡拉花翻车实录：从爱心到抽象派');

-- v3.0.0 自托管短视频：文件在 frontend/public/videos/（本站静态资源，不热链），
-- 来源均为 Pexels 免费素材库，Pexels License 允许免费使用、无需署名；
-- 下载后已压缩至 720p（四条合计约 6.6MB，适合免费档）。来源页：
-- 猫 https://www.pexels.com/video/close-up-of-cats-playing-13668983/
-- 滑板 https://www.pexels.com/video/man-jumping-on-skateboard-in-slow-motion-13062516/
-- 拉花 https://www.pexels.com/video/coffe-art-6758573
-- 校园 https://www.pexels.com/video/college-students-chatting-outdoors-7683446/
INSERT IGNORE INTO videos (title, description, url, embed_url, source_type, cover_gradient, category_id, author_id, duration, is_short, view_count, like_count, favorite_count, comment_count, share_count, status) VALUES
('短视频：奶牛猫的午后洗脸时间', '图书馆门口奶牛猫同款治愈画面：慢动作洗脸、眯眼晒太阳。素材来源：Pexels 免费素材库（Pexels License，可免费使用），已下载自托管本站。', '/videos/cat-playing.mp4', '/videos/cat-playing.mp4', 'mp4', 'linear-gradient(135deg, #111110 0%, #5a7d00 100%)', 1, 3, '00:24', 1, 1260, 214, 38, 0, 12, 1),
('短视频：下课后的校园日常', '教学楼前三位同学有说有笑，阳光正好——这就是大学该有的样子。素材来源：Pexels 免费素材库（Pexels License，可免费使用），已下载自托管本站。', '/videos/campus-students.mp4', '/videos/campus-students.mp4', 'mp4', 'linear-gradient(135deg, #0f766e 0%, #c6f24e 100%)', 1, 2, '00:10', 1, 980, 156, 24, 0, 8, 1),
('滑板慢动作：腾空的那一秒', '滑板场慢动作腾空，新手看完只想立刻去练荡板。素材来源：Pexels 免费素材库（Pexels License，可免费使用），已下载自托管本站。', '/videos/skateboard-trick.mp4', '/videos/skateboard-trick.mp4', 'mp4', 'linear-gradient(135deg, #c2410c 0%, #111110 100%)', 4, 2, '00:07', 0, 870, 143, 19, 0, 6, 1),
('咖啡拉花：从爱心到抽象派的九秒', '奶泡注入浓缩咖啡，拉花成型的治愈瞬间。宿舍咖啡角同款挑战，看看你能拉出什么。素材来源：Pexels 免费素材库（Pexels License，可免费使用），已下载自托管本站。', '/videos/latte-art.mp4', '/videos/latte-art.mp4', 'mp4', 'linear-gradient(135deg, #a16207 0%, #111110 100%)', 4, 3, '00:09', 0, 760, 128, 17, 0, 5, 1);
INSERT IGNORE INTO video_tags (video_id, tag_id) SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('短视频', '校园猫', '校园日常') WHERE v.url = '/videos/cat-playing.mp4';
INSERT IGNORE INTO video_tags (video_id, tag_id) SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('短视频', '校园日常') WHERE v.url = '/videos/campus-students.mp4';
INSERT IGNORE INTO video_tags (video_id, tag_id) SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('视频', '滑板', '运动') WHERE v.url = '/videos/skateboard-trick.mp4';
INSERT IGNORE INTO video_tags (video_id, tag_id) SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('视频', '咖啡', '美食') WHERE v.url = '/videos/latte-art.mp4';

-- v3.0.1 视频声音与封面：cover_image 列由 SchemaMigrator 幂等补齐并回填；
-- 此处 UPDATE 在列已存在时生效（continue-on-error，首启列未建时跳过，迁移器兜底）。
-- 声音：猫/校园/拉花原素材无音轨或静音轨，已合成原创背景音乐音轨；
-- 滑板保留原声并做响度归一。封面为视频最佳帧+编辑式排版（本站自托管）。
UPDATE videos SET cover_image = '/covers/videos/cat-playing.jpg' WHERE url = '/videos/cat-playing.mp4';
UPDATE videos SET cover_image = '/covers/videos/campus-students.jpg' WHERE url = '/videos/campus-students.mp4';
UPDATE videos SET cover_image = '/covers/videos/skateboard-trick.jpg' WHERE url = '/videos/skateboard-trick.mp4';
UPDATE videos SET cover_image = '/covers/videos/latte-art.jpg' WHERE url = '/videos/latte-art.mp4';

-- ================= v3.0.2 真实拍摄视频（YouTube CC BY 下载自托管） =================
-- 用户要求：卡通化视频一概不要。下线全部动画/外链种子视频（Blender开放电影、
-- W3C/MDN示例、archive.org旧片等），只保留本站自托管真实拍摄视频。
-- 先清关联表再删视频行；按 url 精确匹配、幂等，重复启动无副作用，不触碰用户发布视频（/videos/ 自托管与用户外链不在名单内）。
DELETE FROM video_tags WHERE video_id IN (SELECT id FROM videos WHERE url IN (
'https://archive.org/download/BigBuckBunny_124/Content/big_buck_bunny_720p_surround.mp4',
'https://archive.org/download/ElephantsDream/ed_hd_512kb.mp4',
'https://archive.org/download/Sintel/sintel-2048-stereo_512kb.mp4',
'https://archive.org/download/tears_of_steel_720p/tears_of_steel_720p.mp4',
'https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4',
'https://media.w3.org/2010/05/bunny/trailer.mp4',
'https://media.w3.org/2010/05/sintel/trailer.mp4',
'https://test-videos.co.uk/vids/jellyfish/mp4/h264/720/Jellyfish_720_10s_1MB.mp4',
'https://archive.org/download/0158_Build_Your_Vocabulary_00_11_46_00/0158_Build_Your_Vocabulary_00_11_46_00_512kb.mp4',
'https://media.w3.org/2010/05/video/movie_300.mp4',
'https://archive.org/download/selling_as_a_career/selling_as_a_career_512kb.mp4'));
DELETE FROM video_comments WHERE video_id IN (SELECT id FROM videos WHERE url LIKE 'https://archive.org/%' OR url LIKE 'https://media.w3.org/%' OR url LIKE 'https://interactive-examples.mdn.mozilla.net/%' OR url LIKE 'https://test-videos.co.uk/%');
DELETE FROM video_likes WHERE video_id IN (SELECT id FROM videos WHERE url LIKE 'https://archive.org/%' OR url LIKE 'https://media.w3.org/%' OR url LIKE 'https://interactive-examples.mdn.mozilla.net/%' OR url LIKE 'https://test-videos.co.uk/%');
DELETE FROM video_favorites WHERE video_id IN (SELECT id FROM videos WHERE url LIKE 'https://archive.org/%' OR url LIKE 'https://media.w3.org/%' OR url LIKE 'https://interactive-examples.mdn.mozilla.net/%' OR url LIKE 'https://test-videos.co.uk/%');
DELETE FROM videos WHERE url IN (
'https://archive.org/download/BigBuckBunny_124/Content/big_buck_bunny_720p_surround.mp4',
'https://archive.org/download/ElephantsDream/ed_hd_512kb.mp4',
'https://archive.org/download/Sintel/sintel-2048-stereo_512kb.mp4',
'https://archive.org/download/tears_of_steel_720p/tears_of_steel_720p.mp4',
'https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4',
'https://media.w3.org/2010/05/bunny/trailer.mp4',
'https://media.w3.org/2010/05/sintel/trailer.mp4',
'https://test-videos.co.uk/vids/jellyfish/mp4/h264/720/Jellyfish_720_10s_1MB.mp4',
'https://archive.org/download/0158_Build_Your_Vocabulary_00_11_46_00/0158_Build_Your_Vocabulary_00_11_46_00_512kb.mp4',
'https://media.w3.org/2010/05/video/movie_300.mp4',
'https://archive.org/download/selling_as_a_career/selling_as_a_career_512kb.mp4');

-- 新增 8 条 YouTube 真实拍摄视频（均为 Creative Commons Attribution 授权，yt-dlp 核验 license 字段；
-- 已下载转码自托管本站 /videos/，无音轨素材配原创背景音乐，封面为真实帧编辑式排版）
INSERT IGNORE INTO videos (title, description, url, embed_url, source_type, cover_gradient, category_id, author_id, duration, is_short, view_count, like_count, favorite_count, comment_count, share_count, status) VALUES
('灰猫的凝视：绿眼睛特写', '一只灰猫直视镜头，绿眼睛在暗光里格外醒目，治愈系特写。来源：YouTube「Pretty Gray Cat」Copyright Free Video Footage（CC BY 授权）https://www.youtube.com/watch?v=jQojQoKDjoQ ，已下载自托管本站，配原创背景音乐。', '/videos/gray-cat.mp4', '/videos/gray-cat.mp4', 'mp4', 'linear-gradient(135deg, #111110 0%, #5a7d00 100%)', 4, 3, '00:16', 1, 1120, 198, 31, 0, 9, 1),
('滑板腾空一秒：街头实拍', '滑手腾空完成动作的真实瞬间，落地稳不稳看最后。来源：YouTube「Skateboard Trick!」Copyright Free Video Footage（CC BY 授权）https://www.youtube.com/watch?v=S4gNJhyvLkw ，已下载自托管本站，配原创背景音乐。', '/videos/skateboard.mp4', '/videos/skateboard.mp4', 'mp4', 'linear-gradient(135deg, #c2410c 0%, #111110 100%)', 4, 2, '00:20', 1, 940, 167, 22, 0, 7, 1),
('城市车流延时：夜幕下的十字路口', '延时摄影看城市车流如光河流动，适合当学习背景。来源：YouTube「Time Lapse Of Busy City」Freestocks（CC BY 授权）https://www.youtube.com/watch?v=btr-C98GWLI ，已下载自托管本站，配原创背景音乐。', '/videos/city-timelapse.mp4', '/videos/city-timelapse.mp4', 'mp4', 'linear-gradient(135deg, #0f766e 0%, #111110 100%)', 4, 2, '00:25', 1, 860, 132, 18, 0, 6, 1),
('狗狗撒欢时刻：草地上的快乐', '两只狗狗在户外追逐玩耍，快乐会传染。来源：YouTube「Dogs Playing」Freestocks（CC BY 授权）https://www.youtube.com/watch?v=94vJH-7osaw ，已下载自托管本站，配原创背景音乐。', '/videos/dogs-playing.mp4', '/videos/dogs-playing.mp4', 'mp4', 'linear-gradient(135deg, #a16207 0%, #111110 100%)', 4, 3, '00:13', 1, 1030, 186, 27, 0, 8, 1),
('夜晚街头篮球：香港球场实拍', '高楼环绕的露天球场，夜里依然人声鼎沸，街头篮球的烟火气。来源：YouTube「Creative Common Hong Kong Night Basketball Scene」dixcreative（CC BY 授权）https://www.youtube.com/watch?v=GzPRABhP6eI ，已下载自托管本站，保留现场原声。', '/videos/night-basketball.mp4', '/videos/night-basketball.mp4', 'mp4', 'linear-gradient(135deg, #111110 0%, #166534 100%)', 4, 2, '00:40', 0, 1210, 224, 35, 0, 11, 1),
('手冲咖啡一分钟：从研磨到注水', '完整记录一杯手冲咖啡的制作过程，宿舍咖啡角可以照着学。来源：YouTube「Making Coffee」Free Stock Videos（CC BY 授权）https://www.youtube.com/watch?v=PMpo1deDZYY ，已下载自托管本站，配原创背景音乐。', '/videos/making-coffee.mp4', '/videos/making-coffee.mp4', 'mp4', 'linear-gradient(135deg, #78350f 0%, #111110 100%)', 4, 3, '01:03', 0, 790, 141, 20, 0, 5, 1),
('海浪拍岸：听海的声音', '海浪一波波涌上沙滩，保留真实海浪声，适合放松。来源：YouTube「Movement Of Waves On The Beach」Freestocks（CC BY 授权）https://www.youtube.com/watch?v=wSU2DubVnvo ，已下载自托管本站，保留原声。', '/videos/beach-waves.mp4', '/videos/beach-waves.mp4', 'mp4', 'linear-gradient(135deg, #0e7490 0%, #111110 100%)', 4, 3, '00:21', 1, 980, 175, 29, 0, 10, 1),
('小动物玩耍：萌宠日常', '小动物们互动玩耍的真实画面，看完心情变好。来源：YouTube「animals playing」free Videos（CC BY 授权）https://www.youtube.com/watch?v=qgESKw2qDYY ，已下载自托管本站，配原创背景音乐。', '/videos/animals-playing.mp4', '/videos/animals-playing.mp4', 'mp4', 'linear-gradient(135deg, #5a7d00 0%, #111110 100%)', 4, 2, '00:24', 1, 1080, 203, 33, 0, 9, 1);
INSERT IGNORE INTO video_tags (video_id, tag_id) SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('短视频', '校园猫') WHERE v.url = '/videos/gray-cat.mp4';
INSERT IGNORE INTO video_tags (video_id, tag_id) SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('短视频', '滑板', '运动') WHERE v.url = '/videos/skateboard.mp4';
INSERT IGNORE INTO video_tags (video_id, tag_id) SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('短视频', '摄影', '旅行') WHERE v.url = '/videos/city-timelapse.mp4';
INSERT IGNORE INTO video_tags (video_id, tag_id) SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('短视频', '校园日常') WHERE v.url = '/videos/dogs-playing.mp4';
INSERT IGNORE INTO video_tags (video_id, tag_id) SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('视频', '运动') WHERE v.url = '/videos/night-basketball.mp4';
INSERT IGNORE INTO video_tags (video_id, tag_id) SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('视频', '咖啡', '美食') WHERE v.url = '/videos/making-coffee.mp4';
INSERT IGNORE INTO video_tags (video_id, tag_id) SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('短视频', '旅行', '摄影') WHERE v.url = '/videos/beach-waves.mp4';
INSERT IGNORE INTO video_tags (video_id, tag_id) SELECT v.id, t.id FROM videos v JOIN tags t ON t.name IN ('短视频', '校园日常') WHERE v.url = '/videos/animals-playing.mp4';
UPDATE videos SET cover_image = '/covers/videos/gray-cat.jpg' WHERE url = '/videos/gray-cat.mp4';
UPDATE videos SET cover_image = '/covers/videos/skateboard.jpg' WHERE url = '/videos/skateboard.mp4';
UPDATE videos SET cover_image = '/covers/videos/city-timelapse.jpg' WHERE url = '/videos/city-timelapse.mp4';
UPDATE videos SET cover_image = '/covers/videos/dogs-playing.jpg' WHERE url = '/videos/dogs-playing.mp4';
UPDATE videos SET cover_image = '/covers/videos/night-basketball.jpg' WHERE url = '/videos/night-basketball.mp4';
UPDATE videos SET cover_image = '/covers/videos/making-coffee.jpg' WHERE url = '/videos/making-coffee.mp4';
UPDATE videos SET cover_image = '/covers/videos/beach-waves.jpg' WHERE url = '/videos/beach-waves.mp4';
UPDATE videos SET cover_image = '/covers/videos/animals-playing.jpg' WHERE url = '/videos/animals-playing.mp4';

-- ================= v3.0.3 文章去卡通化（真实照片封面 + 内容趣味化） =================
-- 封面全部换 Pexels 免费图库真实照片，自托管 /covers/articles/（Pexels License，
-- 来源清单见 frontend/public/covers/articles/README.md）。以下 UPDATE 按种子标题
-- 精确更新已入库文章封面，幂等可重复执行，不触碰用户发布文章。

UPDATE articles SET cover_image = '/covers/articles/campus-life.jpg' WHERE title = '我的大学生活';
UPDATE articles SET cover_image = '/covers/articles/vue3-notes.jpg' WHERE title = 'Vue3学习笔记';
UPDATE articles SET cover_image = '/covers/articles/java-backend.jpg' WHERE title = 'Java后端开发入门';
UPDATE articles SET cover_image = '/covers/articles/dorm-makeover.jpg' WHERE title = '宿舍改造记：把四人间住出幸福感';
UPDATE articles SET cover_image = '/covers/articles/canteen-review.jpg' WHERE title = '食堂窗口测评：这五家我能连吃一个月';
UPDATE articles SET cover_image = '/covers/articles/club-year.jpg' WHERE title = '加入社团一年后，我收获了什么';
UPDATE articles SET cover_image = '/covers/articles/night-run.jpg' WHERE title = '校园夜跑打卡三十天，身体发生了什么变化';
UPDATE articles SET cover_image = '/covers/articles/library-seat.jpg' WHERE title = '图书馆占座那些事：我的自习室生存指南';
UPDATE articles SET cover_image = '/covers/articles/graduation-countdown.jpg' WHERE title = '毕业季倒计时：和室友的最后一百天';
UPDATE articles SET cover_image = '/covers/articles/math-review.jpg' WHERE title = '考研数学二轮复习：错题本到底怎么用';
UPDATE articles SET cover_image = '/covers/articles/english-listening.jpg' WHERE title = '英语四六级听力精听法，亲测有效';
UPDATE articles SET cover_image = '/covers/articles/calculus-sprint.jpg' WHERE title = '高数期末冲刺：两周从挂科边缘到八十五分';
UPDATE articles SET cover_image = '/covers/articles/pomodoro.jpg' WHERE title = '番茄工作法实测：专注力真的能练出来吗';
UPDATE articles SET cover_image = '/covers/articles/reading-method.jpg' WHERE title = '如何读一本专业书：我的三遍阅读法';
UPDATE articles SET cover_image = '/covers/articles/school-choice.jpg' WHERE title = '考研择校避坑指南：数据比感觉更重要';
UPDATE articles SET cover_image = '/covers/articles/notes-apps.jpg' WHERE title = '笔记软件大横评：手写和电子到底选哪个';
UPDATE articles SET cover_image = '/covers/articles/build-blog.jpg' WHERE title = '从零搭建个人博客：Spring Boot加Vue全记录';
UPDATE articles SET cover_image = '/covers/articles/mysql-index.jpg' WHERE title = 'MySQL索引失效的七种常见写法';
UPDATE articles SET cover_image = '/covers/articles/vite-fast.jpg' WHERE title = '前端工程化入门：Vite为什么这么快';
UPDATE articles SET cover_image = '/covers/articles/git-team.jpg' WHERE title = 'Git协作规范：我们小组踩过的坑';
UPDATE articles SET cover_image = '/covers/articles/redis-cache.jpg' WHERE title = 'Redis缓存穿透、击穿、雪崩一次讲清';
UPDATE articles SET cover_image = '/covers/articles/campus-photo.jpg' WHERE title = '校园摄影入门：手机也能拍出大片感';
UPDATE articles SET cover_image = '/covers/articles/weekend-routes.jpg' WHERE title = '周末去哪儿：学校周边三条宝藏路线';
UPDATE articles SET cover_image = '/covers/articles/coding-playlist.jpg' WHERE title = '宿舍歌单分享：写代码时我循环的十首歌';
UPDATE articles SET cover_image = '/covers/articles/movie-list.jpg' WHERE title = '经典电影补课清单：这五部值得二刷';
UPDATE articles SET cover_image = '/covers/articles/badminton.jpg' WHERE title = '羽毛球场约球指南：新手如何融入球局';
UPDATE articles SET cover_image = '/covers/articles/noodle-shop.jpg' WHERE title = '探店记录：校门口那家开了十年的面馆';
UPDATE articles SET cover_image = '/covers/articles/autumn-recruit.jpg' WHERE title = '秋招时间线全梳理：大三暑假就要开始准备';
UPDATE articles SET cover_image = '/covers/articles/resume-tips.jpg' WHERE title = '简历改了八版后，我总结的五个原则';
UPDATE articles SET cover_image = '/covers/articles/java-interview.jpg' WHERE title = 'Java后端面试高频题：集合与并发篇';
UPDATE articles SET cover_image = '/covers/articles/internship-hunt.jpg' WHERE title = '实习投递复盘：投了六十家之后的心得';
UPDATE articles SET cover_image = '/covers/articles/group-interview.jpg' WHERE title = '群面无领导小组讨论，到底在考察什么';
UPDATE articles SET cover_image = '/covers/articles/sign-offer.jpg' WHERE title = '拿到offer之后：签三方前要确认的细节';
UPDATE articles SET cover_image = '/covers/articles/campus-cat.jpg' WHERE title = '校园猫图鉴：图书馆门口那只奶牛猫的一天';
UPDATE articles SET cover_image = '/covers/articles/canteen-serving.jpg' WHERE title = '食堂阿姨的手抖不抖？我数了三十次打菜';
UPDATE articles SET cover_image = '/covers/articles/after-class.jpg' WHERE title = '为什么下课铃一响，大家都往同一个方向跑';
UPDATE articles SET cover_image = '/covers/articles/dorm-fridge.jpg' WHERE title = '宿舍小冰箱测评：四个人如何分一格冷冻层';
UPDATE articles SET cover_image = '/covers/articles/early-class.jpg' WHERE title = '早八生存指南：提前十分钟真的能改变一天吗';
UPDATE articles SET cover_image = '/covers/articles/library-mystery.jpg' WHERE title = '校园冷知识：图书馆的书为什么总少一本';
UPDATE articles SET cover_image = '/covers/articles/skateboard-week.jpg' WHERE title = '滑板新手第一周：摔了七次后我学会了荡板';
UPDATE articles SET cover_image = '/covers/articles/latte-fail.jpg' WHERE title = '咖啡拉花翻车实录：从爱心到抽象派';

-- 最早三篇模板文改写为真实校园口吻（按标题精确更新种子文章）
UPDATE articles SET summary = '从报到那天拖着两个行李箱，到能闭着眼睛找到食堂最短路线，记录我大学生活的真实变化。',
content = '<p>报到那天我拖着两个行李箱站在校门口，导航显示宿舍还有八百米，我硬是绕了二十分钟。现在想想，那大概是大学生活给我的第一个下马威：地图上很近的路，走起来全是坡。</p><p>第一个月过得像打仗。选课系统凌晨开放，室友四个人守着电脑抢同一门体育课；食堂窗口太多，我连吃了一周同一家的盖饭才敢尝试新窗口；社团招新像赶集，我报了三个，最后只坚持下来一个。忙归忙，每天晚上回宿舍和室友复盘当天的糗事，笑声能把整层楼吵醒。</p><p>真正适应是从学会自己安排时间开始的。没人再替我排课表，我把一周的课、作业和打球时间写进备忘录，居然第一次在期末周没有通宵。图书馆靠窗的位置、操场晚霞、校门口那家面馆，慢慢都变成了我的固定坐标。</p><p>大学生活没有想象中那么轰轰烈烈，更多是把普通日子过顺手的成就感。如果你也刚入学，别慌，迷路、抢不到课、吃腻食堂都是必经环节，过两个月你也会变成给新生指路的人。</p>'
WHERE title = '我的大学生活';
UPDATE articles SET summary = '从选项式 API 切换到组合式 API 的真实体验，附我踩过的三个坑。',
content = '<p>第一次写 Vue3 时我把所有逻辑都塞在一个 setup 里，两百多行，改一个 bug 要上下翻半天。后来才明白，组合式 API 的精髓不是把代码堆在一起，而是按功能拆成一个个小函数，像搭积木一样拼页面。</p><p>我印象最深的是响应式。ref 和 reactive 的区别看文档时觉得简单，自己写的时候把 reactive 对象直接解构，页面死活不更新，查了半小时才知道解构会丢失响应性。还有 watch 和 watchEffect 的选择，前者适合明确监听某个值，后者适合自动收集依赖，用反了就会出现重复请求。</p><p>现在我的习惯是：页面状态用 ref，表单对象用 reactive，复杂逻辑抽成 use 开头的组合函数，请求统一封装。代码量没变少，但找问题快了很多，队友接手也不用猜。</p><p>给刚学 Vue3 的同学一个建议：别急着背 API，先拿一个真实小项目练手，比如做一个待办清单或博客列表，遇到问题再查文档，记得比看十遍教程都牢。</p>'
WHERE title = 'Vue3学习笔记';
UPDATE articles SET summary = '用 Spring Boot 写出第一个能跑的接口后，我才算真正入门后端，这篇记录完整路线。',
content = '<p>我学后端之前以为写接口就是把数据查出来返回，直到自己动手才发现，参数校验、异常处理、统一返回格式，每一样都有讲究。第一个接口我写了整整一个下午，跑通那一刻在宿舍喊出声，室友以为我中了奖。</p><p>路线其实不复杂：先搞懂 Spring Boot 的自动配置和常用注解，写几个增删改查接口；再接数据库，用 MyBatis-Plus 省掉大量重复 SQL；然后学参数校验和全局异常，让接口在出错时也能返回人话；最后加上登录鉴权和密码加密，一个像样的后端就成型了。</p><p>踩过的坑包括：端口被占用查了半天、数据库连接池没配好导致接口偶尔超时、把密码明文存进数据库被学长当场指出。每一个坑都让我对后端多一分敬畏——它不像前端能立刻看到效果，稳定性全靠细节。</p><p>如果你也想入门，别一上来就啃大部头。先做出一个能增删改查的小项目，再回头补原理，成就感会推着你一直学下去。</p>'
WHERE title = 'Java后端开发入门';


-- v3.0.3 新增三篇有趣选题（幂等插入）
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status, created_at)
SELECT '选课系统开放前夜：我们宿舍的抢课作战室', '<p>选课系统晚上八点开放，我们宿舍七点半就进入战备状态。四个人的电脑一字排开，桌上放着打印好的备选课表，像极了电影里的作战室。目标很明确：抢到那门传说中给分好、老师有趣的通识课。</p><p>分工是提前定好的。老大负责查课程评价，排除给分苛刻的雷区；老二做时间表，确保新课不和专业课撞车；老三网络最好，负责主攻第一志愿；我负责在系统转圈时喊口号稳定军心。八点整，页面果然卡成了幻灯片，刷新键被按得发烫。</p><p>八点零七分，老三喊了一声抢到了，整个宿舍爆发出比进球还大的欢呼。剩下的人退而求其次，也都选到了不错的备选。事后复盘，抢课拼的不是手速，是提前做功课：备选方案准备三套，系统再卡也不慌。</p><p>给学弟学妹的经验：选课前把培养方案看清楚，必修课别拖，通识课看评价也要看时间。还有，抢到好课记得请室友喝奶茶，这是我们宿舍的不成文规定。</p>', '选课前夜宿舍四个人分工明确，有人查评价、有人备课表、有人负责在系统崩溃时保持冷静。', (SELECT id FROM categories WHERE name = '校园生活'), (SELECT id FROM users WHERE username = 'wuhao'), '/covers/articles/course-grab.jpg', 860, 112, 0, 1, DATE_SUB(NOW(), INTERVAL 1 DAY)
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '选课系统开放前夜：我们宿舍的抢课作战室');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status, created_at)
SELECT '操场晚霞收集者：把一百个傍晚存进相册', '<p>事情的起因很简单：大一军训结束那天，操场上空烧起一片橘红色的云，所有人都不约而同掏出手机。我拍下了第一张，后来就停不下来了，只要傍晚没课，我就绕到操场看一眼天空。</p><p>收集晚霞的过程像开盲盒。有时是粉紫色的渐变，云层薄得像纱；有时乌云压境，只在地平线留一条金边；下过雨的傍晚最惊艳，跑道上积水倒映着整片天空，等于一次看两个晚霞。我把照片按日期存进相册，翻起来能清楚看到季节的变化。</p><p>后来室友也加入了，谁先看到好看的天空就在群里喊人。期末周复习到崩溃时，去操场站十分钟，看太阳慢慢落下去，焦虑好像也跟着沉下去了。晚霞不解决任何问题，但它提醒你，生活不只有ddl。</p><p>如果你也想开始，不需要相机，手机就够了。固定一个机位，比如操场看台第三排，坚持拍下去，一年后你会拥有一部属于自己的天空日记。</p>', '从大一到大三，我在操场拍了一百多次晚霞，同一片天空每天都不重样。', (SELECT id FROM categories WHERE name = '娱乐休闲'), (SELECT id FROM users WHERE username = 'chenjing'), '/covers/articles/sunset-collection.jpg', 720, 98, 0, 1, DATE_SUB(NOW(), INTERVAL 2 DAY)
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '操场晚霞收集者：把一百个傍晚存进相册');
INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status, created_at)
SELECT '校门口夜市地图：十块钱能吃到什么程度', '<p>月底钱包告急，我决定做个实验：只带十块钱去校门口夜市，看能不能吃饱。出发前室友打赌说我最多买一根烤肠回来，我偏不信邪，揣着一张十块钱就出门了。</p><p>第一站是卖了十几年的鸡蛋灌饼摊，五块钱一个，饼皮现擀现烙，刷上秘制酱料再加一片生菜，拿到手里烫得直换手。第二站去隔壁买了三块钱的烤冷面小份，老板看我是学生，多给了一勺洋葱。最后两块钱买了一杯冰豆浆，边走边喝，居然真的吃饱了。</p><p>夜市的快乐不只是便宜。摊主们大多认识学生，期末周会多给一点，雨天出摊还会提醒你带伞。十块钱买到的不只是食物，还有那种被城市温柔对待的感觉。</p><p>实验结论：十块钱在夜市完全能吃饱，前提是避开网红摊位，找本地人排队的那种。大家有什么私藏的平价摊位，评论区交出来，下次我带二十块去升级版实测。</p>', '拿着十块钱逛校门口夜市，实测能吃饱、吃好，还是只能闻个味。', (SELECT id FROM categories WHERE name = '娱乐休闲'), (SELECT id FROM users WHERE username = 'wangqiang'), '/covers/articles/night-market.jpg', 940, 127, 0, 1, DATE_SUB(NOW(), INTERVAL 3 DAY)
WHERE NOT EXISTS (SELECT 1 FROM articles WHERE title = '校门口夜市地图：十块钱能吃到什么程度');
