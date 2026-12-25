# GitHub 同类项目研究与取舍（v2.7.0）

> 研究日期：2026-12-25。star 数为 2026-12-25 当日量级（约数，会随时间变化）。
> 原则：**好的用、不好的舍弃**；只借鉴思路与交互形态并原创实现，
> **不复制 GPL/AGPL 项目代码**，MIT/Apache 项目亦未直接搬运代码；
> 零新依赖优先，不为改而改——已有功能核查后只补缺口。

## 研究清单

| 项目 | 链接 | Star（约） | 许可证 | 借鉴（思路） | 舍弃及理由 |
|---|---|---|---|---|---|
| Halo | https://github.com/halo-dev/halo | 40.9k | GPL-3.0 | 命令面板搜索、最近搜索 | 整套 CMS / 插件市场：与现有 Spring Boot + Vue 架构重复，引入等于重写；GPL 代码不可复制 |
| theme-earth | https://github.com/halo-dev/theme-earth | 65 | GPL-3.0 | 排版留白、阅读节奏 | Thymeleaf 模板栈：与 Vue SPA 不兼容 |
| mogu_blog_v2 | https://github.com/moxi624/mogu_blog_v2 | 1.8k | Apache-2.0 | 技术栈最接近（Spring Boot + Vue），对照后台与文件上传组织方式 | 微服务 / Elasticsearch / ELK：512MB 免费档跑不动，校园站规模过度工程 |
| VuePress Theme Hope | https://github.com/vuepress-theme-hope/vuepress-theme-hope | 2.5k | MIT | 阅读元信息（时长/字数）、图片预览形态 | 静态站全家桶：本站是动态社区（评论/通知/动态），静态化丢功能 |
| VitePress | https://github.com/vuejs/vitepress | 18.6k | MIT | 即时搜索高亮、键盘导航、主题变量组织 | 文档站信息架构：不适合社区信息流 |
| Discourse | https://github.com/discourse/discourse | 48.2k | GPL-2.0 | 未读状态、引用跳转、@提及思路、草稿自动保存 | Rails 论坛模型：整栈不同，论坛话题模型与博客文章模型不合；GPL 不可复制 |
| Forem | https://github.com/forem/forem | 22.9k | AGPL-3.0 | 卡片信息层级、阅读清单思路、悬浮操作栏 | Rails 栈、AI 向量推荐：无大模型接入计划，本地算法已够用；AGPL 不可复制 |
| Misskey | https://github.com/misskey-dev/misskey | 11.4k | AGPL-3.0 | 信息流切换、通知分组、骨架屏即时反馈 | 联邦（ActivityPub）/ 短帖模型：与校园博客定位不合；AGPL 不可复制 |
| Mastodon | https://github.com/mastodon/mastodon | 50.9k | AGPL-3.0 | 通知分类、媒体焦点裁剪、无障碍细节 | 联邦协议整套：同上；AGPL 不可复制 |
| antfu.me | https://github.com/antfu/antfu.me | 1.1k | MIT（代码） | 极简排版、克制微动效 | 过度极简（内容站需要信息层级）；站内内容为 CC 许可不取用 |
| Aurora（VuePress 主题） | https://github.com/auroral-ui/vuepress-theme-aurora | 1.6k | MIT | 精选大卡、杂志式网格（克制版） | 渐变过载、静态流：视觉克制优先，动态信息流保留 |
| shadcn-vue | https://github.com/radix-vue/shadcn-vue | 10.9k | MIT | 设计令牌、Command / Skeleton 组件形态 | Tailwind 双轨整套引入：与现有设计令牌 + Element Plus 并行会双轨维护、体积倒退 |
| Material Web | https://github.com/material-components/material-web | 11.6k | Apache-2.0 | 移动端触控目标、状态层（hover/press） | Web Components 与 Vue 组件混用：事件/样式双体系，收益小于成本 |
| Ghost | https://github.com/TryGhost/Ghost | 56.1k | MIT | 编辑器与封面图处理流程 | 会员 / Newsletter：校园站无付费订阅需求，引入即闲置 |
| Artalk | https://github.com/ArtalkJS/Artalk | 2.4k | MIT | 评论排序、置顶、只看作者、引用跳转清单 | 引入独立 Go 评论服务、社交登录：多一个服务要运维，现有评论表扩展即可 |
| Waline | https://github.com/walinejs/waline | 3.2k | GPL-2.0 | 评论反应、通知思路 | GPL 服务端替换现有评论系统：许可与迁移成本都不划算 |

## 上传 / 存储专项评估

| 方案 | 结论 | 理由 |
|---|---|---|
| MinIO / Meilisearch / imgproxy 自建服务 | 舍 | Render 免费档 512MB 再跑独立服务不现实，且需运维 |
| S3 兼容对象存储（R2 / B2 / MinIO 托管等） | 用（接入点） | 后端存储抽象 + 环境变量切换；**需站长本人注册账号**，不擅自开通，步骤见 README |
| x-file-storage 等上传库 | 借思路 | 存储与业务分离的抽象形态借鉴，实现零新依赖原创（JDK HttpClient + SigV4） |
| Thumbnailator（服务端缩略图） | 舍 | 前端 Canvas 压缩已覆盖封面场景，服务端再解码缩放徒增 CPU/内存 |
| browser-image-compression（前端压缩库） | 借思路 | Canvas 等比压缩原创实现，零新依赖、首屏体积不倒退 |
| cropper（裁剪） | 暂缓 | 封面用 object-fit 裁切已够用，手动裁剪留待真实需求 |
| tus 分片续传 | 舍 | 封面图 ≤10MB 且前端已压缩，分片是过度工程 |
| blurhash 占位 | 舍（用渐变占位） | 现有渐变+首字兜底已覆盖加载/失败态，blurhash 需存哈希串并改全链路 |
| 本地盘存储（现状） | 保留为默认并如实标注 | Render 免费无持久盘，重启/重新部署后上传文件会丢；UI 与文档均明示，对象存储填环境变量即切换 |

## v2.7.0 实际采用项（与代码对应）

1. **真实封面上传**（Ghost 封面处理 + mogu 上传组织 + browser-image-compression 思路）：
   拖拽/点击上传、Canvas 等比压缩（最长边 1600、质量 0.85、webp/jpeg）、预览/移除/进度/失败重试，
   外链降为备选；后端 `StorageService` 存储抽象（local / S3 兼容 SigV4 原创实现，配置不全明确报错），
   魔数 + 解码尺寸校验防解压炸弹；`/uploads/*` rewrite + 前端域名双保险防破图。
2. **命令面板搜索**（Halo / VitePress / shadcn-vue Command 形态）：
   Ctrl/Cmd+K、移动端全屏 sheet、分组（文章/视频/标签/用户）、高亮、键盘导航、最近搜索、热门词，
   复用现有 BM25+拼音；懒加载不进首屏，与 SearchBox 并存。
3. **评论体验**（Artalk 清单 + Discourse 草稿/跳转 + Waline 反应思路）：
   最新/最热排序、评论点赞（幂等表+乐观更新）、只看作者、作者标识、置顶（作者/管理员权限）、
   深层嵌套折叠、评论/回复草稿自动保存。
4. **首页卡片层级**（Forem 卡片层级 + Aurora 精选大卡克制版 + VuePress Hope 阅读元信息 +
   Material Web 状态层）：阅读时长、标签 chip、收藏数、精选大卡、按压态；
   骨架屏（Misskey 即时反馈）此前已有保留完善，点赞/收藏乐观反馈。
5. **通知**（Misskey/Mastodon 通知分组 + Discourse 跳转）：分组未读计数（真实聚合）、
   评论通知点击直达高亮。

未采用项均已在上表注明理由；后续若站长开通对象存储或提出裁剪/@提及等真实需求，
再按同一原则评估引入。
