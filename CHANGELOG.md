# 变更记录

## v1.2.0（2026-12-24）

参考 GitHub 成熟同类博客项目的功能设计做轻量优化（只借鉴功能设计，未照搬代码，未引入 Redis/ES/MQ 等额外中间件）：
- linhaojun857/aurora（SpringBoot+Vue 前后端分离博客）：借鉴文章分页列表、热门文章排行、作者信息展示等前台阅读体验设计。
- moxi624/mogu_blog_v2（蘑菇博客）：借鉴点赞/浏览量统计与 Docker 一键部署的落地方式（部署已在 v1.1.0 落地，本版补齐统计接口）。
- MQPearth/Blog（Vue+SpringBoot 前后端分离）：借鉴首页文章流 + 侧栏的信息架构。

### 后端
- 文章列表改为 MyBatis-Plus 数据库分页（新增 MybatisPlusConfig 注册分页插件），替换原内存 subList 分页；返回结构保持 success/data/total/page/size 并新增 pages。
- 新增热门文章接口 `GET /api/article/hot?limit=5`（按浏览量、点赞数降序）。
- 新增点赞接口 `POST /api/article/{id}/like`，原子自增 like_count 并返回最新点赞数（此前前端点赞仅本地 +1，刷新即丢失）。
- 浏览量改为 SQL 原子自增，避免并发丢失更新；搜索条件加括号分组，status=1 对全部关键词条件生效。
- 文章补齐作者关联：Article 新增 authorId 与 authorName/authorAvatar（exist=false），列表/热门/详情/搜索批量填充作者信息（一次 IN 查询避免 N+1）；SQL articles 表新增 author_id 列与外键、种子文章补作者，已有 v1.1.0 数据库升级 ALTER 语句见 sql/campus_blog.sql 头部注释。

### 前端
- 首页分页加载（el-pagination，每页 5 篇），搜索时隐藏分页；统计信息文章数改为后端 total。
- 首页新增热门文章侧栏（排名 + 浏览量，点击跳转详情）；文章卡片展示作者与点赞数。
- 文章详情点赞改为调用后端接口并防重复点赞，展示作者；新增顶部阅读进度条。
- 全局暗色模式切换（localStorage 持久化，Element Plus 暗色变量 + 卡片/文字覆盖样式）与回到顶部按钮。
- api/article.js：getArticles 改为参数对象，新增 getHotArticles / likeArticle；分类页/用户主页/后台调用同步更新。

### 版本
- 版本号统一更新为 1.2.0：backend/pom.xml、frontend/package.json、README。

## v1.1.0（2026-12-24）

文档与代码对齐、一键运行落地，不改动原有功能逻辑。

### 修复（代码与文档不一致）
- `application.yml` 不再引用不存在的 `schema.sql` / `data.sql`，移除 `spring.sql.init` 配置；数据库初始化统一使用 `sql/campus_blog.sql`。
- SQL 补齐缺失表：`tags`、`article_tags`、`follows`（与 Tag / ArticleTag / Follow 实体对应），并补标签、文章-标签关联、关注关系种子数据。
- 种子账号与 README 对齐：`admin` / `zhangwei` / `lili`，密码均为 `123456`；密码哈希由 MD5 改为 BCrypt，与后端 `BCryptPasswordEncoder` 对应（原 MD5 种子账号实际无法登录）。
- 删除前端 `src/api/banner.js`：后端无 `/banner` 接口，首页轮播图（Carousel.vue）使用静态数据，前后端保持一致。
- README 项目结构改为真实结构：删除不存在的 `schema.sql` / `data.sql` / `src/test`，补 Docker 相关文件说明。
- 数据库密码去除硬编码：`application.yml` 改为环境变量注入 `DB_URL` / `DB_USERNAME` / `DB_PASSWORD`（默认本地连接）。

### 新增（一键运行）
- `docker-compose.yml`：MySQL 8.0 + 后端 + 前端（nginx 反代 `/api`）三服务一键启动，MySQL 首次启动自动导入 `sql/campus_blog.sql`，后端通过环境变量连接数据库。
- `backend/Dockerfile`（Maven 构建 + JRE 运行）、`frontend/Dockerfile`（Node 构建 + nginx 托管）、`frontend/nginx.conf`。
- Windows 一键脚本 `start.bat`（执行 `docker compose up --build -d` 并提示访问地址与测试账号）。
- `.gitignore`、前后端 `.dockerignore`。

### 版本
- 版本号统一更新为 1.1.0：`backend/pom.xml`、`frontend/package.json`、README。
