# 变更记录

## v3.1.0（2026-12-31）

上线前全面排查修复：
- 安全：真实 IP 解析改走 Cloudflare True-Client-Ip/Cf-Connecting-Ip（边缘覆盖不可伪造）+ XFF 倒数第二段，修复伪造 X-Forwarded-For 首段绕过限流/登录锁定；CORS 收紧为本站域名+本地开发源（APP_CORS_ORIGINS 可追加）；新增安全响应头（nosniff/防点击劫持/Referrer-Policy/API CSP）。
- 异常脱敏：SQL/MyBatis/表结构等内部错误原文不再返回前端（只进服务端日志），统一友好提示；上传缺 file 字段返回 400（此前 500）。
- 后台：/admin 路由相对 redirect 致 404 修复；新增前端守卫（未登录跳登录、非管理员拦截）；用户管理改真实接口（此前硬编码 2 人），新增管理员启用/禁用用户。
- 视频删除：新增 DELETE /api/video/{id}（作者/管理员，关联清理+本地文件删除），视频详情页删除按钮。
- 默认密码：种子账号仍用默认密码登录时前端强制改密弹窗（新密码由用户本人设置，不写代码/仓库）。
- 性能：文章列表公共结果 30s 缓存（写操作失效）；卡片元信息三查合并一次 UNION 往返；行为记录改异步写入；搜索只取所需列+正文截断。
- 一般修复：文章空评论拦截；分页 size 上限 50；命令面板自动聚焦；首页分类筛选按分类向后端取数（此前只过滤推荐子集）；搜索长查询低覆盖率无关结果过滤。

## v3.0.7（2026-12-31）

- 视频发布支持拖拽/点击上传本地视频（MP4/WebM/MOV）：发布页双模式（上传本地视频 / 粘贴链接），拖拽高亮、预览、进度条、移除/重传，移动端可点击选择；上传完成自动填地址，标题默认取文件名、时长自动读取。
- 后端新增 POST /api/file/upload/video：登录校验、扩展名+魔数双校验、走 StorageService 抽象（local 返回 /uploads/ 地址、S3 返回对象存储 URL），单并发保护；不设人为文件大小上限，2GB 技术上限，流式落盘不进堆；视频上传单独限流 6 次/分钟/IP。
- 本站 /uploads/ 上传视频同源直连播放；链接发布同步支持 mov 直链。
- 限制说明：Render 免费档 local 为临时磁盘，服务重启/重新部署后上传文件会丢失，长期保存需接对象存储（APP_S3_*）。

## v3.0.6（2026-12-30）

- 修复后端部署失败根因：DeepSeekTextPolishProvider 有两个构造器但未标注 @Autowired，Spring 回退查找无参构造器失败（BeanCreationException: No default constructor found），自 v2.9.1 起新后端启动即崩溃、部署回滚。主构造器加 @Autowired；审计其余 Bean 无同类问题。

## v3.0.5（2026-12-30）

后端部署修复第二轮：JVM 内存重配（堆256m+元空间144m+代码缓存32m+直接内存16m=448m，上限和低于 Render 免费档 512MB 并留余量，Xms64m 降启动峰值）；Docker 构建依赖拉取与 package 均走 Google 镜像重试 3 次，不再回退直连 Maven Central（429 限流嫌疑）；关 MyBatis 全量 SQL 日志；SQL 初始化模式可通过环境变量 APP_SQL_INIT_MODE 临时关闭做诊断。

## v3.0.4（2026-12-29）

- 后端部署修复：新增 GET /api/health 健康检查（不查数据库，Render healthCheckPath 改为 /api/health，RateLimitFilter 放行），避免部署期探活打 /api/category 查库超时判失败回滚。
- JVM 内存下调（Xmx288m、MaxMetaspaceSize112m 等），为 Render 免费档 512MB 留余量，避免启动峰值被系统杀掉。

## v3.0.3（2026-12-29）

- 文章去卡通化：41 篇种子文章封面全部由卡通 SVG 插画换成 Pexels 真实照片（960×540 裁切压缩、自托管本站、base64 分片构建还原，来源清单见 frontend/public/covers/articles/README.md）；首页横幅与视频兜底封面同步换真实照片，删除全部场景 SVG，前端按标题映射兜底（后端旧数据未迁移时也显示新封面）。
- 内容趣味化：最早三篇模板文（我的大学生活/Vue3学习笔记/Java后端开发入门）改写为真实校园口吻；新增三篇有趣选题（选课抢课作战室、操场晚霞收集者、校门口夜市地图），种子幂等迁移按标题精确更新/插入，不触碰用户文章。

## v3.0.2（2026-12-29）

- 视频区去卡通化：下线全部动画/外链种子视频（Big Buck Bunny、Elephants Dream、Sintel、Tears of Steel、W3C/MDN 示例、archive.org 旧片），data.sql 幂等删除关联与视频行，前端 API 层兜底过滤。
- 新增 8 条 YouTube 真实拍摄视频（CC BY 授权，yt-dlp 核验 license）：灰猫、滑板、城市延时、狗狗、香港夜晚街头篮球、手冲咖啡、海浪、小动物；下载转码自托管本站，无音轨素材配原创背景音乐、篮球/海浪保留原声，封面为真实帧编辑式排版。

## v3.0.1（2026-12-29）

视频声音与封面修复（用户反馈：视频没有声音、封面太垃圾）：

- 根因（ffprobe 实测）：cat-playing/campus-students 无音轨，latte-art 音轨
  为静音（-91dB），skateboard-trick 有原声但偏小（mean -21.9dB）；封面为
  VideoCard 按 id 随机取场景 SVG，与视频内容无关。
- 声音：猫（音乐盒治愈风）/校园（轻快拨弦）/拉花（爵士钢琴风）合成原创
  背景音乐音轨（程序合成、无第三方版权），滑板保留原声 loudnorm 响度归一；
  四条均为 AAC 音轨，mean 音量 -13.6~-19.7dB。播放器原生 controls，
  点击播放有声、静音/音量可调（无自动播放）。
- 封面：抽取每条视频最佳帧做 1280×720 编辑式封面（柠檬绿胶囊徽章、
  大标题排版、时长徽章，与 v3.0 主题统一），自托管
  frontend/public/covers/videos/，base64 分片 + gen-covers.mjs 构建还原。
- 后端：videos 新增 cover_image 列（schema.sql + SchemaMigrator 幂等补齐
  并回填四条种子封面，data.sql 同步 UPDATE）；Video.coverImage 以
  exist=false + fillVideos 原生 SQL 填充；前端 videoCover() 优先
  coverImage、自托管 url 映射兜底（旧后端未部署时封面也生效），
  VideoCard 与播放器 poster 使用新封面。
- 视频 base64 分片与 manifest 按新文件重新生成（合计约 7.5MB）。

## v3.0.0（2026-12-29）

主题改版「编辑式刊物 × 极简网格 × 胶囊 UI × 深浅双模」，纯前沿现代风，
功能保持不变（登录注册/AI 优化面板/搜索命令面板/评论/双布局均保留）：

- 设计令牌重做（design-system.css）：浅色 #F4F4F0/#FFFFFF/#111110/#6B6B66/
  #E3E3DC，深色 #0E0E10/#17171A/#F2F2ED，强调色电光柠檬绿 #C6F24E 配黑字
  （信号橙易与视频红/警告色混，故不用）；旧 --md-* 变量重映射、全站页面
  自动套用，Element Plus CSS 变量统一换肤（主色墨黑、主按钮柠檬绿）。
- 首页重做：编辑式 Hero（clamp(40px,8vw,96px) 超大刊头、衬线斜体英文点缀、
  低透明极光渐变+SVG 噪点、搜索胶囊、mono 元信息数据条、跑马灯标签带）、
  精选区左大卡+右细线排行、粘性玻璃胶囊筛选（四流+分类黑底选中、深色柠檬
  选中，TransitionGroup 重排）、文章网格首行 1 大+2 小不对称、其余三列
  24px 圆角满幅图卡、Shorts 专题横滑带、标签与分类索引、极简大字页脚。
- 顶栏/移动顶栏/移动底栏：粘性玻璃（blur 16）+ 胶囊导航 + 深浅切换 +
  搜索；移动底栏改悬浮玻璃胶囊。深浅偏好 localStorage 持久化，index.html
  内联脚本首屏防闪烁，系统偏好兜底。
- 动效：滚动入场 reveal（IntersectionObserver，stagger）、卡片 hover 图片
  scale 1.05 + 标题下划线生长、筛选重排、跑马灯无缝、骨架屏微光；
  prefers-reduced-motion 全面降级。
- 全站统一：文章详情/视频/登录注册/发布/个人中心/频道/动态/通知/搜索/
  收藏/分类/后台逐页适配并清理硬编码旧色（旧紫蓝 #667eea 等清零，
  语义色/数据色保留）；零外部热链（系统字体栈、SVG 噪点自托管）。
- 有趣内容增量：新增 8 篇校园趣味文章（校园猫图鉴/食堂打菜实测/下课人流
  冷知识/宿舍冰箱测评/早八实验/图书馆冷知识/滑板新手/咖啡拉花翻车）+ 评论
  + 新标签（校园猫/冷知识/测评/滑板/咖啡/早八）；新增 4 条自托管短视频
  （奶牛猫/校园日常/滑板慢动作/咖啡拉花，Pexels 免费素材库、Pexels License，
  下载压缩至 720p 合计约 6.6MB 存 frontend/public/videos/，不热链、不下载
  有版权保护的 YouTube 视频）。种子追加在 data.sql 末尾并全部幂等
  （标题/URL 判重）：data.sql 每次后端启动执行，已部署数据库在后端重新
  部署/重启后自动增量生效，重复启动不重复插入。播放器支持本站相对路径
  视频同源直连。
- 本地部署验收：构建产物本地起服务 + 代理线上后端，逐页点击截图验收
  （PC/移动首页、详情、分类来回切、视频、登录、注册、发布、搜索、深色、
  404、移动底栏），控制台与网络请求检查。

## v2.9.1（2026-12-29）

AI 文字优化直接接入 DeepSeek 大模型，取代 v2.9.0 纯本地实现：

- 新增 DeepSeekTextPolishProvider：JDK HttpClient 调用官方 OpenAI 兼容
  接口 /chat/completions（零新依赖），四种风格系统提示词（不改原意、
  不编造、保留 HTML、标题不标题党、严格 JSON 输出并校验字段）。
- 配置走环境变量 DEEPSEEK_API_KEY（必填才启用）/ DEEPSEEK_MODEL
  （默认 deepseek-chat）/ DEEPSEEK_BASE_URL（默认官方地址）；
  密钥不进代码与仓库，README 写明 Render 后台添加步骤。
- 自动降级：无密钥、文本超 20000 字、60 秒超时、HTTP 非 200
  （含限额/限流）、解析失败时改用本地引擎；响应新增 provider 字段
  （deepseek/local），前端面板小字显示优化来源，前端超时放宽到 150 秒。
- 版本号统一更新为 2.9.1。v2.9.0 未单独推送，推送时与本版一并上线。


## v2.9.0（2026-12-29）

文章发布与视频发布新增 AI 文字优化功能，让文字内容更加优美：

- 后端本地智能优化引擎（LocalTextPolishService）：标点/空格规范化
  （保护 URL/邮箱/数字）、口语化与重复表达清理、四套风格词库
  （优美文艺/简洁流畅/活泼生动/正式规范，适度替换不堆砌）、长句拆分、
  段落整理与超长段落拆段、标题去冗余润色、HTML 正文只优化文本节点；
  不改原意、不丢信息，超长文本分段处理。附优化说明与写作建议。
- 接口 POST /api/smart/text-polish（SmartController）：需登录鉴权，
  复用 RateLimitFilter write 分组限流；variant 参数支持「再优化一版」
  轮换措辞。代码层预留大模型接入点 TextPolishProvider 接口，
  当前不调用任何外部服务，网页无大模型占位。
- 前端可复用面板 TextPolishPanel：风格选择、处理中/唤醒提示、
  空内容与过短提示、优化前后逐字段对比、应用/保留原文/再优化一版；
  写文章页（标题+摘要+正文）与发布视频页（标题+简介）均已接入，
  应用后可撤销恢复原文；移动端底部抽屉面板、触控目标充足。
- 版本号统一更新为 2.9.0。

## v2.8.1（2026-12-29）

用户报告 PC/手机登录与注册都有问题，排查修复（线上实测登录/注册接口与
Cookie 经同源 /api 代理本身正常，问题在冷启动超时与前端状态/布局）：

- 登录/注册请求超时 30s→120s，打开登录/注册页预热后端（填表单期间完成
  冷启动唤醒），提交超过 4 秒显示唤醒提示；拦截器区分超时与断网文案；
  axios 显式 withCredentials。
- 注册页固定 450px 宽度在手机上横向溢出，改 min(450px,100%) + 内边距
  自适应；登录/注册输入框字号 16px 防 iOS 聚焦放大；补 autocomplete /
  autocapitalize 等属性；用户名/邮箱前后端都 trim。
- 注册成功直接自动登录回首页（与后端下发 Cookie 一致，不再跳登录页重登）；
  注册密码规则与后端对齐（6–30 位）。
- 移动底栏登录态改响应式刷新，登录后「我的/发布」不再仍指向登录页。
- 新增 POST /api/user/logout 清除登录 Cookie，顶栏/后台退出时调用
  （此前退出只清 localStorage，Cookie 仍有效 7 天）。
- 版本号统一更新为 2.8.1。

## v2.8.0（2026-12-26）

PC 端与移动端分开（同域名同后端、共享路由/API/状态，仅布局/导航/卡片组件分端）：

- 新增 utils/device.ts：设备判定（≤768px 或触屏小屏）+ 手动切换偏好 localStorage
  持久化，html[data-view] 驱动布局；小屏强制桌面版用 viewport width=1280 缩放，
  设备判定基于 screen 尺寸避免改 viewport 后翻转。
- 移动端独立组件：MobileHeader（精简搜索胶囊 + 分类横滑 + 桌面版切换）、
  MobileBottomNav（首页/视频/发布/消息未读角标/我的，≥44px + 安全区）；
  App.vue 按端动态 import 顶栏/底栏，移动端不加载桌面顶栏、PC 不加载移动组件。
- 桌面 Header 增加「📱 移动版」切换，右下浮钮双向切换，切换即时生效并记住偏好；
  PC 强制移动版内容收成 520px 手机宽居中。
- design-system 新增双端规则：移动单列信息流/侧栏下移、视频双列网格、移动阅读排版、
  命令面板全屏、Element Plus 弹窗变底部 sheet、触控目标 ≥44px。
- 首屏入口 JS/CSS+vendor 约 187 kB（顶栏改为按端懒加载，不倒退）。
- 版本号统一更新为 2.8.0。

## v2.7.1（2026-12-26）

v2.7.0 上线验收发现的两个问题修复：

- 路由兜底：未知路径此前整页白屏，新增 NotFound 404 页（明确提示 + 回首页/看动态）；
  `/moments` 别名 redirect 到真正的动态页 `/feed`。
- 首页数据条「个标签」此前模板用了不存在的变量一直显示 —，改用真实标签数 tagCloud.length
  （加载中显示占位符）。
- 版本号统一更新为 2.7.1。

## v2.7.0（2026-12-25）

GitHub 研究落地版：研究清单与取舍见 docs/RESEARCH-github.md（star 为 2026-12-25 量级），
只借思路原创实现、不复制 GPL/AGPL 代码、零新依赖；已有功能核查后只补缺口。

- 真实封面上传：WriteArticle 拖拽/点击上传 + 前端 Canvas 等比压缩（最长边 1600、质量 0.85、
  优先 webp 回退 jpeg、GIF 原样保动画）+ 预览/移除/进度/失败重试，外链输入降为备选并提示
  自托管优先与本地盘易失风险；后端 FileController 重构为 StorageService 存储抽象
  （local 默认 + S3 兼容：APP_STORAGE_TYPE=s3 与 APP_S3_ENDPOINT/BUCKET/ACCESS_KEY/
  SECRET_KEY/PUBLIC_BASE_URL/REGION 环境变量，JDK HttpClient + SigV4 PUT 原创实现，
  配置不全明确报错不静默回退）；魔数保留并新增解码尺寸校验（单边 ≤8000px、≤40MP
  防解压炸弹，webp 手工解析帧头）；render.yaml 加 /uploads/* rewrite 与 APP_* env 占位，
  前端 resolveMediaUrl 在 onrender 域名直拼后端域名双保险，本地 dev 走 vite proxy；
  README 写明对象存储开通步骤（站长本人注册填 env）与本地盘易失警告。
  核查：头像/后台图片上传接口此前已存在，本版统一走同一存储抽象。
- 命令面板搜索：Ctrl/Cmd+K 唤起、顶栏搜索入口、移动端全屏 sheet、分组文章/视频/标签/用户
  （搜索接口新增 tags/users 真实分组，不暴露邮箱）、关键词高亮、键盘上下+回车、Esc 关闭、
  焦点恢复、最近搜索 localStorage、热门词、骨架反馈；复用 BM25+拼音，懒加载 chunk 不进首屏，
  与现有 SearchBox 并存不冲突。
- 评论体验：最新/最热排序（新增 comment_likes 幂等唯一约束 + 点赞接口 + 前端乐观更新回滚）、
  只看作者、作者标识、置顶标识、深层嵌套（depth≥2）折叠展开、评论与回复草稿 localStorage
  自动保存；置顶 pinned 列幂等迁移（SchemaMigrator），仅文章作者/管理员可置顶（权限校验）。
- 首页卡片层级：阅读时长（后端按正文长度估算）、标签 chip（可点进搜索）、收藏数
  （article_favorites 真实计数，卡片元信息批量填充无 N+1）、推荐/热门首条精选大卡克制版、
  按压态；骨架屏此前已有保留，文章点赞/收藏改乐观反馈失败回滚。
- 通知：分组 Tab 未读计数（后端 GROUP BY 真实聚合，全部/评论/回复/点赞收藏/关注/订阅更新）、
  评论/回复通知带 commentId 点击直达并高亮评论（旧通知无锚点只进文章）。
- 首屏体积：入口 JS/CSS+vendor 304,460 B（v2.6.0 为 304,612 B，-152 B 不倒退；命令面板/页脚/暗色覆盖样式均懒加载，暗色用户另加载 1.25 kB dark-overrides.css）。
- 版本号统一更新为 2.7.0。

## v2.6.0（2026-12-25）

按 ChatGPT 2026-12-25 建议落地四项：Element Plus 按需加载、阅读体验、首页信息流、安全审计；并按用户要求重做首页视觉（纯前沿现代设计）。

- 按需加载：unplugin-vue-components@0.26.0 + unplugin-auto-import@0.17.5 + ElementPlusResolver 锁版本；去掉全量注册与全量 CSS，中文 locale 经 ElConfigProvider 生效；去掉手工 vendor 合并使懒加载路由组件不回流首屏；首屏入口 JS/CSS 1,548,564 B → 304,612 B（-80.3%，gzip 约 105.7 KiB）。
- 阅读体验：目录由 h2/h3 生成（平滑滚动、滚动高亮、移动端收起不遮挡）、阅读进度条、预计阅读时间（汉字/400）、代码块复制、阅读位置恢复提示（localStorage）。
- 首页四流：推荐（登录智能推荐带真实推荐理由，未登录降级热门+登录提示）/关注（无关注空状态引导）/最新（分页）/热门（名次 chip），每流骨架/重试/空状态兜底；视觉重做为流体渐变光晕+玻璃拟态+编辑式大字+微交互，参考 Awwwards/MD3 与 2025 设计趋势，只借设计语言，零外部热链。
- 安全审计：新增服务端登录态（HMAC HttpOnly Cookie，改密失效）；文章/评论作者取登录态、更新删除校验本人或管理员、管理员接口鉴权、重置密码仅管理员或本人验原密码、文件上传须登录+魔数校验；通知/收藏仅本人，关注去掉默认管理员 userId；视频代理域名白名单/端口与保留 IP 拒绝/Range 限幅/并发限制；点赞收藏关注等 7 组唯一索引启动时幂等补建（先去重）+接口幂等；登录失败 5 次锁定 15 分钟（账号+IP 与 IP 双维度）；sql 初始化脚本改 INSERT IGNORE 不再重置已改密码，README 移除测试账号明文密码。
- 注意：部署后已登录用户需重新登录一次；建议 Render 设置 APP_AUTH_SECRET，用户自发布外站视频域名可用 VIDEO_PROXY_ALLOWED_HOSTS 追加白名单。
- 版本号统一更新为 2.6.0。

## v2.5.0（2026-12-24）

视觉与体验升级 + 真人测试/接口回归问题修复。设计参考来源：Material Design 3（语义色角色 primary #6750A4、primary-container #EADDFF、surface #FEF7FF、色调海拔、状态层 hover 8%/press 12%、48px 触控目标、type scale）、Awwwards 趋势（大标题层级、克制配色、卡片指针微反应、入场 reveal、深色非纯黑+局部光晕）、站酷校园社区（清新低饱和、模块化卡片、沉浸式插画 Banner、大圆角搜索框、作者+互动数据行）。只借鉴设计语言，未使用任何第三方素材；字体为系统字体栈，图片为本站自托管 SVG。

- 设计令牌统一：新建 `frontend/src/styles/design-system.css`（颜色角色/圆角/阴影/间距/字体层级/动效，深浅两套），通用组件类（chip/胶囊按钮/空状态/骨架屏）集中管理，替换散落硬编码；Element Plus 中文语言包（分页显示「共 x 条」），toast 下移不遮顶栏。
- 首页 Hero：本站场景插画背景层+渐变光晕+大标题层级+真实数据条（文章/分类/标签数，加载前占位不造假）；文章卡 hover 上浮/封面微缩放/信息层级（分类 chip、标题、摘要、作者+互动行）；侧栏热门排行奖牌序号、标签云 chip 精致化。
- 顶栏/底部导航毛玻璃、active 胶囊、点击区 ≥48px 且单一高亮（/search 不双亮、/login 不误亮首页）；按钮/输入状态层与焦点环；页面切换 fade/slide 过渡；骨架屏覆盖首页/列表/详情/评论/相关推荐，数据回来前不显示假空状态与 0；空状态插画感（渐变光晕圆+文案+按钮）。
- 文章详情：正文行宽 ≤72ch、行高 1.8、标题/引用/代码/表格/图片样式、阅读进度条美化；文末新增相关推荐（同分类/共同标签，新接口 `GET /api/smart/article/{id}/related`）。
- 视频：16:9 封面、时长徽标、频道头像行；Shorts 9:16 横滑 scroll-snap 与视觉区分（红边/⚡徽标），竖卡裁横图取右侧场景避开文字残字，文章封面左对齐保左侧文字；播放器按素材真实比例自适应（横屏 Shorts 不塞竖框），时长未知不显示 0:00，元信息对齐。
- 移动端：间距/点击区/横滑顺滑（-webkit-overflow-scrolling+scroll-snap）、底部安全区、顶栏与底部导航窄屏不溢出；微动效克制，`prefers-reduced-motion` 关闭动画。
- 搜索修复：标签筛选行换行不溢出；联想下拉提交/Esc/失焦可靠关闭且过期结果不重开；分组总数与总计同源修差 1（新增 articleTotal/videoTotal）；分类选项并行加载+加载提示、热门词初始展示；相关性加覆盖率惩罚与短语精确命中加分，弱相关不再靠前。
- 智能修复：摘要与要点去重（作者摘要优先，短文不整篇复制）；关键词碎片过滤加强（停用字扩充、子串/bigram 重叠去重）；情感结论按实际最大占比生成并带百分比，中性补百分比（新增 neutralRate）。
- 频道默认打开有内容页签、作者名不压横幅；登录页移除明文测试账号、加登录中反馈，alert 改 toast。
- 数据修正（data.sql 幂等）：水母/花开/辛特尔短视频无关标签修正；空时长补齐（ffprobe 实测 flower 00:05、bunny 预告 00:33、sintel 预告 00:52、movie_300 05:00）；33 篇种子文章发布时间按标题 CRC32 确定性分散（仅种子标题，不动用户文章）；后台标题列宽/溢出省略、时间格式化。
- 安全：`GET /api/user` 列表/详情不再暴露邮箱（JSON 中完全不含 email/password 字段；本人邮箱仅登录/注册响应返回，个人页从登录缓存预填，后台列表移除邮箱列）；排查频道/动态/评论/通知/关注等接口均只返回昵称头像。存储型 XSS 双层防护：后端入库白名单净化（自实现 HtmlSanitizer，文章正文/标题/摘要、评论、视频标题/简介），前端渲染 DOM 白名单净化覆盖存量（文章详情、写文章预览）。
- 性能：搜索中心公共结果缓存 45s、游客推荐缓存 60s、摘要/情感/相关文章缓存、视频列表 latest/hot/likes 前 3 页缓存；推荐候选与文章列表瘦身查询（不查正文，后台编辑传 full=1）；搜索/推荐候选上限 300。
- 接口规范：不存在接口 404（原 500）、参数缺失/类型错误 400、notification 缺 userId 三个接口统一 400；旧 `/api/article/search` 统一走搜索中心逻辑（支持拼音，返回结构兼容）；请求失败统一 toast（拦截器延迟提示+去重，页面已提示不重复，后台轮询静默）。
- 版本号统一更新为 2.5.0。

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
