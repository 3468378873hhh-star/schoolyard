-- v1.2.0：articles 新增 author_id 列。已有 v1.1.0 数据库升级时执行：
-- ALTER TABLE articles ADD COLUMN author_id BIGINT COMMENT '作者用户ID' AFTER category_id;
-- ALTER TABLE articles ADD CONSTRAINT fk_articles_author FOREIGN KEY (author_id) REFERENCES users(id) ON DELETE SET NULL;

CREATE DATABASE IF NOT EXISTS campus_blog DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;

USE campus_blog;

CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '用户ID',
    username VARCHAR(50) NOT NULL UNIQUE COMMENT '用户名',
    password VARCHAR(255) NOT NULL COMMENT '密码(BCrypt加密)',
    email VARCHAR(100) COMMENT '邮箱',
    avatar VARCHAR(255) COMMENT '头像地址',
    nickname VARCHAR(50) COMMENT '昵称',
    role INT DEFAULT 0 COMMENT '角色(0:普通用户,1:管理员)',
    status INT DEFAULT 1 COMMENT '状态(0:禁用,1:启用)',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户表';

CREATE TABLE IF NOT EXISTS categories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '分类ID',
    name VARCHAR(50) NOT NULL UNIQUE COMMENT '分类名称',
    description VARCHAR(200) COMMENT '分类描述',
    sort_order INT DEFAULT 0 COMMENT '排序顺序',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='分类表';

CREATE TABLE IF NOT EXISTS articles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '文章ID',
    title VARCHAR(200) NOT NULL COMMENT '文章标题',
    content LONGTEXT NOT NULL COMMENT '文章内容',
    summary VARCHAR(500) COMMENT '文章摘要',
    category_id BIGINT COMMENT '分类ID',
    author_id BIGINT COMMENT '作者用户ID',
    cover_image VARCHAR(255) COMMENT '封面图片',
    view_count INT DEFAULT 0 COMMENT '浏览次数',
    like_count INT DEFAULT 0 COMMENT '点赞次数',
    comment_count INT DEFAULT 0 COMMENT '评论次数',
    status INT DEFAULT 1 COMMENT '状态(0:草稿,1:发布)',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE SET NULL,
    FOREIGN KEY (author_id) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='文章表';

CREATE TABLE IF NOT EXISTS comments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '评论ID',
    article_id BIGINT NOT NULL COMMENT '文章ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    content TEXT NOT NULL COMMENT '评论内容',
    parent_id BIGINT DEFAULT 0 COMMENT '父评论ID(0表示顶级评论)',
    status INT DEFAULT 1 COMMENT '状态(0:禁用,1:启用)',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    FOREIGN KEY (article_id) REFERENCES articles(id) ON DELETE CASCADE,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='评论表';

CREATE TABLE IF NOT EXISTS tags (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '标签ID',
    name VARCHAR(50) NOT NULL UNIQUE COMMENT '标签名称',
    color VARCHAR(20) COMMENT '标签颜色',
    status INT DEFAULT 1 COMMENT '状态(0:禁用,1:启用)',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='标签表';

CREATE TABLE IF NOT EXISTS article_tags (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '关联ID',
    article_id BIGINT NOT NULL COMMENT '文章ID',
    tag_id BIGINT NOT NULL COMMENT '标签ID',
    UNIQUE KEY uk_article_tag (article_id, tag_id),
    FOREIGN KEY (article_id) REFERENCES articles(id) ON DELETE CASCADE,
    FOREIGN KEY (tag_id) REFERENCES tags(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='文章标签关联表';

CREATE TABLE IF NOT EXISTS follows (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '关注ID',
    user_id BIGINT NOT NULL COMMENT '关注者用户ID',
    follow_id BIGINT NOT NULL COMMENT '被关注用户ID',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    UNIQUE KEY uk_user_follow (user_id, follow_id),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (follow_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='关注表';

-- 测试账号密码均为 123456（BCrypt 哈希，与后端 BCryptPasswordEncoder 对应）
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
