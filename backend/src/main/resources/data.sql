INSERT INTO users (username, password, email, nickname, role, status) VALUES
('admin', '$2a$10$dmhjCXPUTj7aMPIHhsGMbupKF/RrkDH3V3Tp/0Y1g0DxgFFzNa5ma', 'admin@example.com', '管理员', 1, 1),
('zhangwei', '$2a$10$dmhjCXPUTj7aMPIHhsGMbupKF/RrkDH3V3Tp/0Y1g0DxgFFzNa5ma', 'zhangwei@example.com', '张伟', 0, 1),
('lili', '$2a$10$dmhjCXPUTj7aMPIHhsGMbupKF/RrkDH3V3Tp/0Y1g0DxgFFzNa5ma', 'lili@example.com', '李丽', 0, 1)
ON DUPLICATE KEY UPDATE password=VALUES(password), email=VALUES(email), nickname=VALUES(nickname), role=VALUES(role), status=VALUES(status);

INSERT IGNORE INTO categories (name, description, sort_order) VALUES
('校园生活', '记录校园里的点点滴滴', 1),
('学习心得', '分享学习经验和心得', 2),
('技术分享', '技术文章和编程技巧', 3),
('娱乐休闲', '娱乐八卦和休闲时光', 4),
('求职招聘', '求职信息和招聘资讯', 5);

INSERT INTO articles (title, content, summary, category_id, author_id, cover_image, view_count, like_count, comment_count, status) VALUES
('我的大学生活', '<p>大学生活是人生中最美好的时光之一...</p><p>在这里，我结识了很多好朋友，学到了很多知识...</p>', '记录我丰富多彩的大学生活', 1, 2, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=beautiful%20campus%20life%20sunset%20university&image_size=landscape_16_9', 156, 23, 8, 1),
('Vue3学习笔记', '<p>Vue3带来了很多新特性，比如Composition API...</p><p>响应式系统也有很大改进...</p>', '分享Vue3的学习心得和体会', 3, 3, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=Vue.js%20programming%20code%20modern%20tech&image_size=landscape_16_9', 234, 45, 12, 1),
('Java后端开发入门', '<p>Spring Boot是目前最流行的Java后端框架...</p><p>本文介绍如何快速搭建一个Spring Boot项目...</p>', 'Java后端开发的入门指南', 3, 2, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=Java%20programming%20backend%20development&image_size=landscape_16_9', 189, 34, 15, 1);

INSERT INTO comments (article_id, user_id, content, parent_id, status) VALUES
(1, 2, '写得真好！', 0, 1),
(1, 2, '同感，大学生活确实很美好', 1, 1),
(2, 2, '感谢分享，学到了很多', 0, 1),
(3, 2, '期待更多技术文章', 0, 1);

INSERT IGNORE INTO tags (name, color, status) VALUES
('校园', '#409EFF', 1),
('Vue', '#67C23A', 1),
('Java', '#E6A23C', 1),
('生活', '#F56C6C', 1);

INSERT IGNORE INTO article_tags (article_id, tag_id) VALUES
(1, 1), (1, 4), (2, 2), (3, 3);

INSERT IGNORE INTO follows (user_id, follow_id) VALUES
(2, 1), (3, 1), (3, 2);
