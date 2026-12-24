# 变更记录

## v2.4.1（2026-12-24）

- 修复分类点击仍需刷新：根因为顶栏分类常驻、分类间切换时 Category 组件被 Vue 复用且只在 onMounted 读 route.params.id 加载，参数变化不重新请求。Category 新增 watch 路由参数重新加载（重置列表/标题/封面失败状态，序号防快速切换旧请求覆盖）；App.vue router-view 对带参数页面（分类/文章/视频/频道/个人页）按路由名+id 加 key 强制重挂载，无参数页面按路由名避免搜索等场景丢状态。ArticleDetail/VideoDetail/Channel/UserProfile/SearchCenter 原有 watch 保留，双重保障且不重复请求。
- 版本号统一更新为 2.4.1。

## v2.4.0（2026-12-24）

- 修复移动端点击需刷新才能进入：根因为全路由懒加载+频繁部署时移动端缓存旧 index.html，首次点击引用已删除的旧 hash chunk，动态导入 404 静默失败。新增 chunk 加载失败自愈（router.onError + vite:preloadError 捕获，sessionStorage 按目标路径防死循环，自动硬刷新到目标页）；index.html 加 no-cache meta；render.yaml 静态站加 headers（HTML no-cache、/assets/* immutable 长缓存、/covers/* 周缓存）。
- 点击体验：卡片整卡改为 router-link 语义，封面/图标 pointer-events none，floating-actions 容器不挡点击，移动端 tap-highlight/touch-action 优化，底部导航点击区加大。
- 内容丰富化：新增种子文章 30 篇（5 分类均衡、8 位作者、每篇 4 段正文、封面轮换本站场景图）、评论 66 条（含 17 条嵌套回复）、标签 +13 并关联约 70 条、关注 +14、视频 +3 条（学习/求职分类补齐，开放素材实测可达）；全部幂等。早期 3 篇重复种子文章幂等去重（保留最小 id，评论/标签/点赞/收藏/通知引用转移合并，只动种子标题）。
- 空状态兜底：分类/动态/收藏/通知/搜索/视频/频道空时显示图标+说明+入口按钮，搜索空结果给热门词 chips，不再空白。
- 版本号统一更新为 2.4.0。

## v2.3.0（2026-12-24）

- 图片丰富化：参考站酷（zcool.com.cn）校园文创扁平插画、花瓣/新图网校园场景构图（仅借鉴扁平色块、建筑地标、四季/晚霞配色等设计语言，未下载或热链任何有版权图片），原创重绘全部自托管封面为场景插画 SVG：校园生活（晚霞教学楼+林荫道+学生）、校园日常、Vue3/Java/技术（代码编辑器窗口）、学习心得（台灯书本咖啡）、娱乐休闲/音乐现场（舞台幕布放映机）、求职招聘（城市+公文包+增长曲线）、课堂时光（黑板课桌），并新增图书馆、运动场、日常咖啡、黄昏校园 4 张，共 14 张 960×540 封面 + 3 张 1200×450 轮播图，全部位于 frontend/public/covers/ 本站自托管，零外部图片域名。
- 视频卡片封面改为场景插画图（按视频 id 稳定分配 8 张场景图），加载失败回退原渐变封面，不留空白。
- 素材许可：全部为本项目原创 SVG 矢量绘制，无第三方图片素材，无需署名；设计灵感来源为站酷/花瓣/新图网公开页面。
- 版本号统一更新为 2.3.0。

## v2.2.3（2026-12-24）

- 修复图片加载不出来：全部图片改为本站自托管，不再依赖外部图片域名。新增 frontend/public/covers/ 本地 SVG 封面 8 张（校园生活/Vue3/技术/学习/娱乐/求职/日常/Java，MD3 配色渐变+几何装饰+大字）与 1200×450 轮播图 3 张。
- 种子文章封面改指 /covers/*.svg；data.sql 幂等 UPDATE 迁移已入库的失效 AI 生图封面（其余同类外链封面/头像清空走兜底），sql/ 初始化脚本同步。
- 前端兜底：ArticleCard/ArticleDetail/Category/Feed 封面加载失败显示渐变+首字（不再留空白）；轮播图失败露出渐变背景；个人页头像改用首字母头像组件；后台图片预览去掉写死的 localhost 地址。
- 版本号统一更新为 2.2.3。

## v2.2.2（2026-12-24）

- 修复视频加载不出来：种子视频原 Google 示例桶已不再公开（403）且国内无法直连。新增后端视频流代理 `GET /api/video/stream/{id}`（仅代理已入库 mp4/webm、SSRF 公网校验、手动重定向逐跳校验、转发 Range/206 支持拖动、流式转发不占内存），前端播放器改走同域代理，失败时显示提示+重新加载/打开原链接兜底；限流新增 stream 分组 600 次/分钟/IP。
- 种子视频换源：4 部 Blender 开放电影改经 archive.org 分发，4 条短视频换 W3C/MDN CC0 等开放素材；data.sql 幂等 UPDATE 迁移已入库旧种子。
- 版本号统一更新为 2.2.2。

## v2.2.1（2026-12-24）

- 分享链接预览：index.html 增加 Open Graph / Twitter Card 元信息、description、theme-color 与 SVG favicon，新增 1200×630 分享封面图 og-cover.png，解决分享到他人处显示占位图的问题。
- 版本号统一更新为 2.2.1。

## v2.2.0（2026-12-24）

工程与性能优化，不整栈重写、不引入新外部服务。

- 后端本地 TTL 缓存：ConcurrentHashMap 自实现（命名空间隔离、条目上限、JSON 序列化副本防污染），覆盖文章热门/分类/标签/标签云/搜索热门/视频热门与相关推荐（60–120s），写操作整命名空间失效，个性化结果不入缓存。
- 接口限流：令牌桶按 IP+路径分组（登录 10/分钟、写 30/分钟、读 300/分钟），超限 429 + Retry-After，健康检查豁免，环境变量可调。
- 数据库索引：14 个常用查询索引，启动时查 information_schema 幂等创建（MySQL 8 无 CREATE INDEX IF NOT EXISTS），失败不阻断启动。
- 连接池/JVM：Hikari maximum-pool-size=5 等适配 Aiven 免费档；Dockerfile JVM 加 SerialGC、MaxMetaspaceSize=128m（512MB 免费档）。
- 前端：Vite manualChunks 拆 vendor-vue/element-plus/axios，主包 JS 1.15MB→19KB、CSS 381KB→11.5KB，vendor 可长期缓存；全站图片 loading=lazy；api 层与 utils 迁移 TypeScript（strict，vue-tsc 校验通过），旧 .js 改为转发 shim 兼容仓库历史文件。
- 版本号统一更新为 2.2.0。

## v2.1.0（2026-12-24）

底层算法优化，全部本地算法、不接大模型、无新依赖，接口路径与返回结构兼容（新增 score/reason 等字段）。

- 推荐：兴趣画像向量化（标签/分类维度，收藏5/点赞3/评论2/浏览1 × 14 天半衰期衰减）+ 余弦相似度；轻量协同过滤（共同点赞/收藏用户相似度取邻居加分）；关注作者加权、已读降权（×0.35）、已点赞/收藏排除；冷启动热门+新鲜度；尾部探索位避免信息茧房；每篇附推荐理由。文章详情支持 userId 参数记录浏览行为。
- 摘要：TextRank 句子图（阻尼 0.85 迭代）+ MMR（λ=0.7）去重选句；关键词改为 TextRank 词图排序。
- 情感：正/负词表扩至 110/108 词，否定词翻转、程度副词加权、表情/颜文字权重，附 avgScore。
- 搜索：BM25（k1=1.2、b=0.75，标题×3/摘要×2/标签×2 加权）多关键词排序；拼音首字母与全拼片段匹配（内置 887 常用字映射，suggest 同步支持）；中文 2-gram + 英文单词分词。
- 版本号统一更新为 2.1.0。

## v2.0.0（2026-12-24）

把 Muse 在线空间版 v1.6.0 的核心功能移植到源码版（Vue3+ElementPlus + Spring Boot/MyBatis-Plus），独立网址与在线版功能对齐。不引入新外部服务、不接大模型（智能功能均为本地算法，服务层预留不可见接入位置）。

### 新增
- 视频板块：videos/video_comments/video_likes/video_favorites/video_tags 表；视频列表/Shorts 横滑/详情（B站 BV、YouTube、MP4/webm 链接解析与嵌入播放）/发布视频/点赞收藏分享/嵌套评论/相关推荐/订阅作者/频道页；8 个开放许可示例视频种子。
- 社交与通知：动态流（关注流/发现流）、notifications 表与通知接口（评论/回复/点赞/收藏/关注/订阅更新、未读数、批量已读）、顶栏铃铛与通知页。
- 文章收藏/点赞切换（article_likes/article_favorites）、评论嵌套回复与作者信息填充、关注接口支持 userId 参数。
- 搜索中心：多关键词、分类+标签筛选、相关/最新/最热排序、搜索建议、热门搜索（search_logs）、关键词高亮。
- 本地智能：抽取式摘要+关键词、评论情感洞察、兴趣推荐（冷启动热门）、标签云；behavior_events 行为记录。
- 写文章页 + 草稿自动保存/草稿箱（localStorage）；Material Design 3 视觉升级（浅紫+深色、毛玻璃胶囊导航、Hero、大圆角卡片、移动端底部导航）。
- 种子数据全幂等：users 改 INSERT IGNORE（不再重置已改密码）、articles/comments 按内容判重，重复启动不重复插入。

### 版本
- 版本号统一更新为 2.0.0：backend/pom.xml、frontend/package.json、README。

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
