# 校园博客系统 v3.0.5

> 📜 版本时间轴：每一版源码与对应 commit 见 [docs/VERSIONS.md](docs/VERSIONS.md)，
> 提交历史：https://github.com/3468378873hhh-star/schoolyard/commits/main

## 项目简介

校园博客系统是一个功能完善的校园内容分享平台，采用前后端分离架构，使用 Vue 3 + Spring Boot 开发。

## v3.0.1 视频声音与封面修复

用户反馈视频无声、封面太差：ffprobe 实测猫/校园两条无音轨、拉花音轨为
静音、封面为按 id 随机场景 SVG。修复：三条无声视频合成原创背景音乐音轨
（程序合成，无版权问题）、滑板保留原声做响度归一，四条均有正常音量 AAC
音轨；封面改为视频最佳帧 + 编辑式排版（柠檬绿徽章/大标题/时长，
frontend/public/covers/videos/ 自托管，base64 分片构建还原）。后端新增
videos.cover_image 列（SchemaMigrator 幂等补齐+回填），前端按 coverImage
优先、url 映射兜底，播放器加 poster。

## v3.0.0 主题改版（编辑式刊物 × 极简网格 × 胶囊 UI × 深浅双模）

全站视觉重做，功能不变：浅色底 #F4F4F0 / 深色底 #0E0E10，强调色电光柠檬绿
#C6F24E 配黑字；首页编辑式超大刊头 + 极光渐变噪点 Hero + 跑马灯标签带、
精选左大卡右细线列表、粘性胶囊筛选（四流+分类，TransitionGroup 重排）、
首行不对称文章网格、Shorts 专题横滑带、极简大字页脚；玻璃顶栏/移动玻璃
胶囊底栏均可切换深浅模式并记住偏好（localStorage，首屏防闪烁）；Element
Plus 全局换肤，文章/视频/登录注册/发布/个人/后台统一新主题。零外部热链。
内容增量：8 篇校园趣味文章 + 4 条 Pexels 免费素材自托管短视频
（frontend/public/videos/，来源与授权见该目录 README）；种子在 data.sql
末尾幂等追加，后端每次启动执行，已部署数据库重新部署/重启后自动增量生效。

## v2.9.1 DeepSeek 大模型接入版

AI 文字优化直接接入 DeepSeek 大模型（用户 2026-12-29 决定），取代 v2.9.0
的纯本地实现（本地引擎保留为自动降级）：

- 配置全部走环境变量，密钥不写进代码/仓库：
  - `DEEPSEEK_API_KEY`：必填才启用大模型（在 DeepSeek 开放平台创建）；
  - `DEEPSEEK_MODEL`：可选，默认 `deepseek-chat`；
  - `DEEPSEEK_BASE_URL`：可选，默认 `https://api.deepseek.com`。
- Render 部署时添加密钥：打开 Render 后台 → campus-blog-api 服务 →
  Environment → Add Environment Variable → Key 填 `DEEPSEEK_API_KEY`、
  Value 粘贴密钥 → Save Changes（会自动重新部署）。本地运行则在启动前
  设置同名环境变量。
- 无密钥 / 超时（60 秒）/ 限额限流 / 响应解析失败 / 文本超 20000 字时，
  自动降级本地优化引擎，用户无感；优化面板小字显示来源
  （「由 DeepSeek 大模型优化」或「由本地优化引擎处理」）。
- 接口仍为 POST /api/smart/text-polish，需登录 + 限流防滥用；
  四种风格提示词要求不改原意、不编造、保留 HTML 结构、严格 JSON 输出。

## v2.9.0 AI 文字优化版

文章发布与视频发布新增「AI 优化文字」：标题、摘要/简介、正文一键润色，
让文字更优美。四种风格可选（优美文艺 / 简洁流畅 / 活泼生动 / 正式规范），
优化前后对比预览，可应用、保留原文、再优化一版，应用后可撤销恢复原文；
附优化说明与开头/结尾写作建议。移动端为底部抽屉面板。

- 实现为后端本地智能优化引擎（标点规范化、口语清理、风格词库、长句拆分、
  段落整理、标题润色），不调用外部服务，与现有本地算法 AI 一致；
  代码层预留大模型接入点（TextPolishProvider 接口），将来接入只需替换实现。
- 接口 POST /api/smart/text-polish，需登录，复用写接口限流防滥用。

## v2.8.1 登录/注册修复版

- 冷启动不再误报失败：登录/注册请求超时放宽到 120 秒（免费档后端唤醒可达
  1–2 分钟，此前统一 30 秒超时先报「网络连接失败」）；打开登录/注册页即预热
  后端，提交慢时显示「服务器唤醒中」提示；超时与断网分开提示。
- 移动端注册表单不再横向溢出（固定 450px 改自适应宽度）；输入框字号 16px
  防 iOS 聚焦自动放大；用户名/邮箱自动去首尾空格（前后端都做），补
  autocomplete 属性方便密码管理器填充。
- 注册即登录与后端一致（此前注册成功跳登录页再登一次）；注册密码规则与
  后端对齐为 6–30 位（强度条仍提示强弱）。
- 移动底栏登录态即时刷新（此前登录后「我的/发布」仍跳登录页，需刷新）；
  退出登录新增后端接口真正清除登录 Cookie（此前只清 localStorage）。

## v2.8.0 PC / 移动双端分离版

同域名、同后端、共享路由/API/业务逻辑，前端按设备走两套布局（不拆域名、不拆部署）：

- 设备判定：视口 ≤768px 或触屏小屏自动走移动布局，其余走桌面布局；
  顶栏与右下浮钮均可手动切换「移动版 / 桌面版」，偏好存 localStorage 即时生效
  （小屏强制桌面版按 1280 宽缩放呈现，PC 强制移动版收成手机宽居中）。
- 移动端：独立精简顶栏（搜索胶囊唤起命令面板 + 分类横滑）、底部导航
  （首页/视频/发布/消息带未读角标/我的，触控 ≥44px + 安全区）、单列信息流、
  弹窗变底部 sheet、命令面板全屏、移动阅读排版。
- PC 端：多列栅格、侧边栏、悬停态、Ctrl/Cmd+K、宽屏阅读目录侧栏保持不变。
- 按端懒加载：移动端不下载桌面顶栏，PC 不下载移动顶栏/底栏；首屏入口约 187 kB。

## v2.7.1 验收修复版

- 未知路径不再整页白屏：新增 404 兜底页（提示 + 回首页/看动态入口），`/moments` 别名跳转真正的动态页 `/feed`。
- 首页数据条「个标签」改用真实标签数（此前模板变量不存在，一直显示 —）。

## v2.7.0 GitHub 研究落地版

按 GitHub 同类项目研究（完整清单、许可证与取舍理由见 [docs/RESEARCH-github.md](docs/RESEARCH-github.md)，
只借思路原创实现，不复制 GPL/AGPL 代码，零新依赖）：

- 真实封面上传：写文章拖拽/点击上传，前端 Canvas 等比压缩（最长边 1600、质量 0.85、webp/jpeg），
  预览/移除/进度/失败重试；外链输入保留为备选并提示自托管优先。后端存储抽象
  local（默认）+ S3 兼容对象存储（环境变量切换，JDK HttpClient + SigV4 原创实现，无 SDK 依赖，
  配置不全明确报错）；图片魔数 + 解码尺寸校验（单边 ≤8000px、≤40MP 防解压炸弹）。
  **Render 免费档无持久盘，local 模式上传文件在服务重启/重新部署后会丢失**，长期保存须开通对象存储（见下）。
- 命令面板搜索：Ctrl/Cmd+K 唤起（懒加载不进首屏），移动端全屏 sheet，分组文章/视频/标签/用户，
  高亮、键盘上下+回车、最近搜索、热门词，复用 BM25+拼音；与页面内 SearchBox 并存不冲突。
- 评论体验：最新/最热排序（评论点赞幂等表 + 乐观更新）、只看作者、作者标识、深层嵌套折叠、
  评论/回复草稿自动保存、文章作者/管理员置顶（权限校验）。
- 首页卡片层级：阅读时长、标签 chip、收藏数、精选大卡（克制版）、按压态；骨架屏与点赞收藏乐观反馈完善。
- 通知：分组未读计数（后端真实聚合）、评论通知点击直达并高亮评论。

### 对象存储开通步骤（站长本人操作，Muse 不代注册）

1. 注册一个 S3 兼容对象存储（任选其一，免费额度足够校园站）：
   Cloudflare R2（需绑卡验证，免费 10GB）/ Backblaze B2 / 自建 MinIO（需自有服务器）。
2. 创建一个桶（Bucket），如 `campus-blog`，并开启公开读（R2 需绑定公开域名或启用 r2.dev 公开访问）。
3. 创建 API 密钥（Access Key ID / Secret Access Key），权限只给该桶读写。
4. 在 Render 控制台打开后端服务 `campus-blog-api` → Environment，设置：
   `APP_STORAGE_TYPE=s3`、`APP_S3_ENDPOINT`（如 `https://<account-id>.r2.cloudflarestorage.com`）、
   `APP_S3_BUCKET`、`APP_S3_ACCESS_KEY`、`APP_S3_SECRET_KEY`、
   `APP_S3_PUBLIC_BASE_URL`（公开访问域名，如 `https://pub-xxxx.r2.dev`，不填则用 endpoint/bucket 拼）、
   `APP_S3_REGION`（R2 填 `auto`，AWS S3 填区域如 `ap-southeast-1`）。
5. 保存后 Render 自动重新部署后端；登录站点写文章上传一张封面，提示「封面已上传到对象存储」
   且封面地址为公开域名即成功。此后上传文件不再受 Render 重启影响。
   未开通前上传仍可用（local），但重启/重新部署后文件会丢失、封面变破图（前端有渐变兜底）。

## v2.6.0 按需加载 + 阅读体验 + 首页信息流 + 安全审计

按 ChatGPT 2026-12-25 优化建议落地（对象存储与内容运营留待后续版本）：

- Element Plus 按需加载：unplugin-auto-import + unplugin-vue-components + ElementPlusResolver，后台/编辑器/播放器按路由分包，首屏入口 JS/CSS 由约 1512 KiB 降至约 298 KiB（-80%）。
- 阅读体验：文章目录（平滑滚动+滚动高亮，移动端可收起）、阅读进度条、预计阅读时间、代码块复制、阅读位置恢复提示。
- 首页信息流与视觉重做：推荐/关注/最新/热门四流切换，推荐卡片带真实依据的推荐理由，未登录降级热门并提示登录；纯前沿现代设计（流体渐变光晕、玻璃拟态、编辑式大字排版、微交互），无外部热链。
- 安全审计修复：新增服务端登录态（HMAC 签名 HttpOnly Cookie），资源级权限（文章/评论/资料/管理员接口）、通知与收藏仅本人、视频代理域名白名单与并发限制、点赞/收藏/关注唯一约束幂等、登录失败锁定；初始化脚本不再重置已改密码，README 不再明文列出测试账号密码。部署后已登录用户需重新登录一次。

## v2.5.0 设计与体验

- 设计系统：`frontend/src/styles/design-system.css` 统一设计令牌（语义色角色、圆角、色调海拔阴影、8dp 间距、type scale、状态层、动效），深浅两套一致；系统字体栈 + 本站自托管 SVG 插画，零外部图片/字体热链。
- 设计参考（只借鉴设计语言，不使用第三方素材）：Material Design 3（语义色/状态层/48px 触控目标）、Awwwards 趋势（大标题层级、克制配色、入场 reveal、深色光晕）、站酷校园社区（清新低饱和、模块化卡片、大圆角搜索、作者+互动数据行）。
- 首页 Hero 插画氛围 + 真实数据条、卡片 hover 微动效、骨架屏加载态、空状态插画感、页面切换过渡、文章阅读排版（72ch/1.8 行高）、视频/Shorts 比例适配，均支持 `prefers-reduced-motion`。
- 安全与性能：公开接口不暴露邮箱、富文本前后端白名单净化防存储型 XSS、搜索/推荐/视频列表本地缓存与瘦身查询、接口 404/参数校验规范化、请求失败统一 toast。

## 技术栈

### 前端
- **框架**: Vue 3
- **构建工具**: Vite 5
- **UI组件库**: Element Plus
- **HTTP客户端**: Axios
- **路由**: Vue Router 4

### 后端
- **框架**: Spring Boot 3.2.0
- **Java版本**: JDK 21
- **ORM框架**: MyBatis-Plus 3.5.5
- **数据库**: MySQL 8.1.0
- **安全框架**: Spring Security + BCrypt

## 项目结构

```
campus-blog-v2.7.0/
├── backend/                 # 后端Spring Boot项目
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/       # Java源代码
│   │   │   │   └── com/example/campusblog/
│   │   │   │       ├── config/       # 配置类
│   │   │   │       ├── controller/   # 控制器
│   │   │   │       ├── dto/          # 数据传输对象
│   │   │   │       ├── entity/       # 实体类
│   │   │   │       ├── mapper/       # MyBatis Mapper接口
│   │   │   │       └── service/      # 服务层
│   │   │       └── resources/    # 配置文件
│   │   │           ├── mapper/    # MyBatis XML映射文件
│   │   │           └── application.yml   # 应用配置（环境变量注入）
│   ├── Dockerfile            # 后端镜像构建
│   └── pom.xml               # Maven依赖配置
│
├── frontend/                 # 前端Vue项目
│   ├── src/
│   │   ├── api/             # API接口封装
│   │   ├── components/       # 公共组件
│   │   ├── router/          # 路由配置
│   │   ├── views/           # 页面组件
│   │   ├── App.vue          # 根组件
│   │   └── main.js          # 入口文件
│   ├── package.json         # NPM依赖配置
│   ├── vite.config.js       # Vite配置
│   ├── Dockerfile           # 前端镜像构建（nginx）
│   ├── nginx.conf           # nginx 反代 /api 到后端
│   └── index.html           # HTML入口
│
├── sql/                     # 数据库脚本
│   └── campus_blog.sql      # 数据库初始化脚本
│
├── docker-compose.yml       # 一键启动（MySQL+后端+前端）
├── start.bat                # Windows 一键启动脚本
├── CHANGELOG.md             # 版本变更记录
└── README.md                # 项目说明文档
```

## 功能特性

### 用户模块
- ✅ 用户注册与登录（BCrypt密码加密）
- ✅ 用户信息管理
- ✅ 头像上传
- ✅ 关注/粉丝功能

### 文章模块
- ✅ 文章发布与编辑
- ✅ 文章搜索
- ✅ 分类筛选
- ✅ 点赞功能（接口持久化，v1.2.0）
- ✅ 文章列表数据库分页 + 首页分页加载（v1.2.0）
- ✅ 热门文章侧栏（按浏览量/点赞排序，v1.2.0）
- ✅ 文章作者信息关联展示（v1.2.0）
- ✅ 浏览量原子自增（v1.2.0）

### 阅读体验（v1.2.0）
- ✅ 暗色模式切换（localStorage 持久化）
- ✅ 文章详情阅读进度条
- ✅ 回到顶部按钮

### 分类与标签
- ✅ 文章分类管理
- ✅ 标签系统
- ✅ 文章标签关联

### 评论系统
- ✅ 文章评论
- ✅ 评论列表展示

### 首页轮播图
- ✅ 首页轮播图展示
- ✅ 仅在首页显示，不影响其他页面

### 管理后台
- ✅ 文章管理
- ✅ 分类管理
- ✅ 评论管理
- ✅ 用户管理

### v2.2.1 新功能（移植自在线空间版 v1.6.0）
- ✅ 视频板块（YouTube 风格）：视频列表、Shorts 横滑、详情嵌入播放（B站/YouTube/MP4 直链）、发布视频链接解析、点赞/收藏/分享/嵌套评论/相关推荐/订阅作者、频道页
- ✅ 社交动态流（关注作者新文章/新视频，游客发现流）与消息通知（评论/回复/点赞/收藏/关注/订阅更新，铃铛未读、分类、批量已读、点击跳转）
- ✅ 文章收藏与点赞切换、嵌套评论回复
- ✅ 搜索中心：多关键词、分类+标签筛选、相关/最新/最热排序、搜索建议、热门搜索、关键词高亮
- ✅ 本地算法智能功能：抽取式智能摘要+关键词、评论情感洞察、兴趣推荐（冷启动热门）、热门排行+标签云（不接外部大模型）
- ✅ 写文章页草稿自动保存+草稿箱（localStorage）
- ✅ Material Design 3 视觉：浅紫色系+深色模式、毛玻璃顶栏胶囊导航、首页 Hero、大圆角卡片、移动端底部导航
- ✅ 数据库新增 videos/video_comments/video_likes/video_favorites/video_tags/article_likes/article_favorites/notifications/behavior_events/search_logs 表，种子数据全幂等（含 8 个开放许可示例视频）

### v2.2.1 算法优化（全部本地算法）
- ✅ 推荐：兴趣画像向量（标签/分类权重+余弦相似度）、行为时间衰减（半衰期 14 天）、已读降权、轻量协同过滤（共现点赞/收藏）、冷启动热门、探索位防信息茧房、推荐理由
- ✅ 摘要：TextRank 句子图 + MMR 去重选句，TextRank 词图关键词
- ✅ 情感：110/108 词词典 + 否定词翻转 + 程度副词加权 + 表情符号权重
- ✅ 搜索：BM25 排序（标题加权）、多关键词、拼音首字母/全拼匹配（内置 887 常用字映射）

### v2.2.1 工程与性能优化
- ✅ 后端本地 TTL 缓存（热门/分类/标签/标签云/搜索热门，写操作失效，JSON 副本防污染）
- ✅ 接口限流（令牌桶按 IP 分组：登录 10/分钟、写 30/分钟、读 300/分钟，超限 429）
- ✅ 数据库 14 个常用查询索引（启动时幂等创建）；Hikari 连接池与 JVM 参数针对 512MB 免费档调优（SerialGC）
- ✅ 前端 manualChunks 拆 vendor（主包 1.15MB → 19KB，vendor 可长期缓存）、图片懒加载
- ✅ api 层与 utils 迁移 TypeScript（strict + vue-tsc 校验）

## 快速开始

### 方式一：Docker 一键启动（推荐）

环境要求：已安装 Docker Desktop（或 Docker Engine + Compose）。

```bash
docker compose up --build -d
```

Windows 用户也可以直接双击根目录的 `start.bat`。

启动后访问 http://localhost 即可（前端 nginx 将 `/api` 反代到后端 8080，MySQL 首次启动自动导入 `sql/campus_blog.sql`）。
停止服务：`docker compose down`（加 `-v` 同时删除数据库数据卷，下次启动会重新导入种子数据）。

数据库密码默认 `campus_blog_123`，可通过环境变量覆盖：

```bash
DB_PASSWORD=你的密码 docker compose up --build -d
```

### 方式二：本地开发启动

#### 环境要求
- JDK 21+
- Node.js 18+
- MySQL 8.0+
- Maven 3.6+

#### 1. 数据库配置

创建数据库并导入数据：

```bash
mysql -u root -p
CREATE DATABASE campus_blog DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE campus_blog;
SOURCE sql/campus_blog.sql;
```

#### 2. 后端启动

数据库连接通过环境变量注入（`application.yml` 中 `DB_URL` / `DB_USERNAME` / `DB_PASSWORD`，默认本地 `localhost:3306/campus_blog`、用户 `root`、密码为空）：

```bash
cd backend
# 按本机 MySQL 实际情况设置（Windows CMD 用 set，PowerShell 用 $env:DB_PASSWORD="..."）
export DB_URL="jdbc:mysql://localhost:3306/campus_blog?useUnicode=true&characterEncoding=utf8&useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true"
export DB_USERNAME=root
export DB_PASSWORD=你的MySQL密码
mvn clean install
mvn spring-boot:run
```

后端服务启动在 http://localhost:8080

#### 3. 前端启动

```bash
cd frontend
npm install
npm run dev
```

前端服务启动在 http://localhost:5173

#### 4. 访问系统

打开浏览器访问 http://localhost:5173

## 测试账号

| 用户名 | 密码 | 角色 |
|--------|------|------|
| admin | 请联系管理员获取/自行设置 | 管理员 |
| zhangwei | 请联系管理员获取/自行设置 | 普通用户 |
| lili | 请联系管理员获取/自行设置 | 普通用户 |

> 出于安全原因，本文档不再明文列出测试账号密码。首次部署后请立即修改管理员密码。

## API接口

### 用户接口
- `POST /api/user/login` - 用户登录
- `POST /api/user/register` - 用户注册
- `GET /api/user` - 获取用户列表
- `GET /api/user/{id}` - 获取用户详情
- `PUT /api/user/{id}` - 更新用户信息

### 文章接口
- `GET /api/article?page=1&size=5&categoryId=` - 分页获取文章列表（返回 data/total/page/size/pages，含作者信息）
- `GET /api/article/hot?limit=5` - 热门文章（按浏览量、点赞数排序）
- `GET /api/article/{id}` - 获取文章详情（浏览量自增）
- `POST /api/article/{id}/like` - 文章点赞（返回最新点赞数）
- `GET /api/article/search` - 搜索文章

### 分类接口
- `GET /api/category` - 获取分类列表

### 标签接口
- `GET /api/tag` - 获取标签列表

### 评论接口
- `GET /api/comment/article/{id}` - 获取文章评论

### v2.2.1 新增接口
- `GET /api/video/list`、`GET /api/video/{id}`、`POST /api/video`、`POST /api/video/{id}/like|favorite|share`、`GET /api/video/{id}/related`、`GET/POST /api/video/{id}/comments`、`GET /api/video/author/{authorId}` - 视频板块
- `GET /api/video/stream/{id}`：mp4/webm 直链视频流代理（后端转发源站，支持 Range 拖动；仅代理已入库视频）
- `GET /api/feed?userId=` - 社交动态流；`GET /api/notification?userId=`、`/unread-count`、`POST /api/notification/read` - 消息通知
- `POST /api/article/{id}/favorite`、`GET /api/article/{id}/state`、`GET /api/user/{id}/favorites|favorite-videos`、`GET /api/channel/{userId}` - 收藏与频道
- `GET /api/search`、`/api/search/suggest`、`/api/search/hot` - 搜索中心
- `GET /api/smart/article/{id}/summary|sentiment`、`/api/smart/recommend`、`/api/tag/cloud` - 本地智能算法

## 配置文件

### 后端配置 (backend/src/main/resources/application.yml)
```yaml
spring:
  datasource:
    url: ${DB_URL:jdbc:mysql://localhost:3306/campus_blog?...}
    username: ${DB_USERNAME:root}
    password: ${DB_PASSWORD:}
  servlet:
    multipart:
      max-file-size: 10MB
      max-request-size: 10MB
```

### 前端代理配置 (frontend/vite.config.js)
```javascript
server: {
  proxy: {
    '/api': {
      target: 'http://localhost:8080',
      changeOrigin: true
    }
  }
}
```

## 项目版本

- **版本号**: v3.0.5
- **发布日期**: 2026-12-29
- 变更记录见 [CHANGELOG.md](CHANGELOG.md)
- **开发者**: 校园博客开发团队

## 许可证

本项目仅供学习交流使用。
