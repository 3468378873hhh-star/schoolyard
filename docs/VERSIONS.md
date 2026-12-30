# 校园博客系统 · 版本时间轴

每一版源码都已推送到本仓库（`3468378873hhh-star/schoolyard`，main 分支），
可按时间轴查看任意一版的代码：

- **提交历史（时间轴）**：https://github.com/3468378873hhh-star/schoolyard/commits/main
- 点开下表任意 commit 链接，即可查看该版本的全部文件与变更；
  在 commit 页面点 “Browse files” 可浏览该版本完整源码，也可下载该 commit 的 zip。
- 各版本源码包（zip）保存在本地 `your_files/campus-blog-vX.Y.Z.zip`，文件名见下表。

| 版本 | 日期 (Asia/Shanghai) | Commit | 主要变更 | 源码包 |
|---|---|---|---|---|
| v3.1.0 | 2026-12-31 | [e0730d2](https://github.com/3468378873hhh-star/schoolyard/commit/e0730d260ad11cec76c4e00fa18d762c1150ee6a) | 上线前排查修复（XFF伪造限流修复/异常脱敏/CORS收紧+安全头/后台路由守卫/视频删除接口/管理员禁用用户/默认密码改密弹窗/文章列表缓存+查询合并提速/空评论拦截/分页上限/分类筛选取数/搜索无关过滤） | campus-blog-v3.1.0.zip |
| v3.0.7 | 2026-12-31 | [3fd42fc](https://github.com/3468378873hhh-star/schoolyard/commit/3fd42fceae622c4df62ef708b596208b339bba91) | 视频拖拽上传本地文件发布（双模式/拖拽高亮/预览/进度/移除重传；后端上传接口魔数校验+流式落盘+不限大小2GB技术上限+单独限流；/uploads同源播放） | campus-blog-v3.0.7.zip |
| v3.0.6 | 2026-12-30 | [ee2fe68](https://github.com/3468378873hhh-star/schoolyard/commit/ee2fe6848cc6b4dcdf0bf8109e921d4e8e508e22) | 修复后端部署失败根因：DeepSeekTextPolishProvider双构造器未标@Autowired致Spring启动崩溃回滚，主构造器加@Autowired | campus-blog-v3.0.6.zip |
| v3.0.5 | 2026-12-30 | [0daebbe](https://github.com/3468378873hhh-star/schoolyard/commit/0daebbe0dced179161448123d69f9fdf732d5772) | 后端部署修复第二轮（JVM内存重配上限和448m、构建走镜像重试3次不回退Central、关全量SQL日志、SQL初始化可环境变量关） | campus-blog-v3.0.5.zip |
| v3.0.4 | 2026-12-29 | [1e1476c](https://github.com/3468378873hhh-star/schoolyard/commit/1e1476c5dcbf5000641052d6d18fdd8cbc29f371) | 后端部署修复（/api/health 不查DB健康检查+render.yaml healthCheckPath、JVM内存下调留余量） | campus-blog-v3.0.4.zip |
| v3.0.3 | 2026-12-29 | [c27f28b](https://github.com/3468378873hhh-star/schoolyard/commit/c27f28ba2546966bbb8164661e51eee3c76ad4a0) | 文章去卡通化：41篇种子文章封面换Pexels真实照片自托管（标题映射前端兜底+种子幂等迁移、删除场景SVG、横幅/视频兜底同步真实照片）；三篇模板文改写+新增三篇有趣选题 | campus-blog-v3.0.3.zip |
| v3.0.2 | 2026-12-29 | 随 v3.0.3 一并推送 | 视频去卡通化：下线动画/外链种子视频（幂等删除+前端过滤），新增8条YouTube CC BY真实拍摄视频下载自托管（有声、真实帧封面） | campus-blog-v3.0.2.zip |
| v3.0.1 | 2026-12-29 | 随 v3.0.3 一并推送 | 视频声音与封面修复（无声视频合成原创背景音乐音轨、滑板原声响度归一；最佳帧编辑式封面自托管、videos.cover_image 列幂等迁移+前端 url 映射兜底、播放器 poster） | campus-blog-v3.0.1.zip |
| v3.0.0 | 2026-12-29 | [3c0941a](https://github.com/3468378873hhh-star/schoolyard/commit/3c0941a230181e331835135436fd3ce3d7e92422) | 主题改版「编辑式刊物 × 极简网格 × 胶囊 UI × 深浅双模」（柠檬绿强调、编辑式 Hero+跑马灯、精选/不对称网格/粘性胶囊筛选、玻璃顶栏与移动胶囊底栏、深浅双模全站统一、Element Plus 换肤、硬编码旧色清理；功能不变，本地部署逐页验收；后端构建改走 Google Maven 镜像+重试，修复 Central 429 部署失败；自托管视频 base64 分片构建还原） | campus-blog-v3.0.0.zip |
| v2.9.1 | 2026-12-29 | [dbda56a](https://github.com/3468378873hhh-star/schoolyard/commit/dbda56a24f0946e1441706aacdee8586a15054b3) | AI 文字优化接入 DeepSeek 大模型（环境变量密钥、四风格提示词、严格 JSON；无密钥/失败自动降级本地引擎，面板显示来源；取代未单独推送的 v2.9.0） | campus-blog-v2.9.1.zip |
| v2.9.0 | 2026-12-29 | 随 v2.9.1 一并推送 | AI 文字优化（文章/视频发布一键润色：四种风格、对比预览、应用/撤销/再优化一版；后端本地引擎 + 大模型接入点预留） | campus-blog-v2.9.0.zip |
| v2.8.1 | 2026-12-29 | [f8bc40a](https://github.com/3468378873hhh-star/schoolyard/commit/f8bc40abf000d44914d13ceb8ce08ee534accafb) | 登录/注册修复（冷启动超时放宽+预热唤醒提示、移动注册表单溢出、输入去空格/自动填充、注册即登录、移动底栏登录态即时刷新、退出清 Cookie） | campus-blog-v2.8.1.zip |
| v2.8.0 | 2026-12-26 | [3633f90](https://github.com/3468378873hhh-star/schoolyard/commit/3633f90a440cf0ad5e6ab0e215264ede4540c5e1) | PC/移动双端分离（同域名双布局：设备判定+手动切换记偏好、移动独立顶栏/底栏、单列信息流与底部 sheet、按端懒加载） | campus-blog-v2.8.0.zip |
| v2.7.1 | 2026-12-26 | [bca30ac](https://github.com/3468378873hhh-star/schoolyard/commit/bca30acdded2bdecb1d7f3630fb7ed41ade76324) | 验收修复（未知路径 404 兜底页 + /moments 别名跳 /feed；首页标签统计改真实标签数） | campus-blog-v2.7.1.zip |
| v2.7.0 | 2026-12-25 | [6259e31](https://github.com/3468378873hhh-star/schoolyard/commit/6259e316d208d7abee866c5a3cd278b5c4a31fc5) | GitHub 研究落地（封面真实上传+存储抽象/命令面板搜索/评论点赞排序置顶草稿/卡片层级/通知分组未读与直达高亮，见 docs/RESEARCH-github.md） | campus-blog-v2.7.0.zip |
| v2.6.0 | 2026-12-25 17:30 | [9c6ae2b](https://github.com/3468378873hhh-star/schoolyard/commit/9c6ae2bc5dfb3e3a098177ed1629cfec5b475e73) | Element Plus 按需加载（首屏 -80%）+ 阅读体验（目录/进度/预计时长/代码复制/位置恢复）+ 首页四流与前沿现代视觉重做 + 安全审计（登录态/资源级权限/SSRF 白名单/幂等唯一约束/登录锁定） | campus-blog-v2.6.0.zip |
| v2.5.0 | 2026-12-25 00:04 | [e9e364f](https://github.com/3468378873hhh-star/schoolyard/commit/e9e364fc691b0de55aa00010678a9ea8b1519b2a) | 设计升级（设计令牌/Hero/骨架屏/阅读排版）+ 测试问题修复（相关推荐、搜索修复、封面不裁切、播放器自适应、邮箱隐私、XSS 净化、性能缓存） | campus-blog-v2.5.0.zip |
| v2.4.1 | 2026-12-24 23:46 | [9d4f440](https://github.com/3468378873hhh-star/schoolyard/commit/9d4f44023e5fcffae844fc1d57b51ff37a350e50) | 修复分类切换需刷新（Category watch 路由参数 + router-view 按参数 key 重挂载） | campus-blog-v2.4.1.zip |
| v2.4.0 | 2026-12-24 23:34 | [9ca1901](https://github.com/3468378873hhh-star/schoolyard/commit/9ca1901bbca242771c526ea77d71b22386287eff) | 移动端点击自愈（chunk 失效自动恢复+缓存策略）+ 内容丰富化（33 篇文章/74 评论/25 标签/11 视频） | campus-blog-v2.4.0.zip |
| v2.3.0 | 2026-12-24 23:21 | [9b22fcb](https://github.com/3468378873hhh-star/schoolyard/commit/9b22fcb4630fce0a4c51b328cd4c48d36d5a0f73) | 场景插画封面丰富化（17 张原创 SVG 自托管，零外部图片域名） | campus-blog-v2.3.0.zip |
| v2.2.3 | 2026-12-24 23:13 | [f5c2e1b](https://github.com/3468378873hhh-star/schoolyard/commit/f5c2e1ba77c2aeac1497cd13a8eae68a3b43dc97) | 图片全部本地化（自托管 SVG 封面/轮播/头像兜底，修复破图） | campus-blog-v2.2.3.zip |
| v2.2.2 | 2026-12-24 22:54 | [6745427](https://github.com/3468378873hhh-star/schoolyard/commit/674542786bb140d887d29478d366627f4c9a4495) | 视频流代理修复加载失败（Range 转发/SSRF 防护）+ 种子视频换源 | campus-blog-v2.2.2.zip |
| v2.2.1 | 2026-12-24 22:33 | [ca6f07a](https://github.com/3468378873hhh-star/schoolyard/commit/ca6f07ae2ae42146a7fa4b615b8204569fff0ad3) | 分享链接预览 OG 元信息与封面图 | campus-blog-v2.2.1.zip |
| v2.2.0 | 2026-12-24 21:58 | [348a94c](https://github.com/3468378873hhh-star/schoolyard/commit/348a94c62c8a3e559b78a8966f58ff9babe71c53) | 工程与性能优化（TTL 缓存/限流/索引/连接池调优/vendor 拆包/api+utils TypeScript） | campus-blog-v2.2.0.zip |
| v2.1.0 | 2026-12-24 21:48 | [11959c8](https://github.com/3468378873hhh-star/schoolyard/commit/11959c8e5576741eecbe04400a0f6241c19290b4) | 本地算法优化（兴趣画像余弦推荐+轻量协同过滤/TextRank+MMR 摘要/情感否定与程度/BM25+拼音搜索） | campus-blog-v2.1.0.zip |
| v2.0.0 | 2026-12-24 21:21 | [760fe9c](https://github.com/3468378873hhh-star/schoolyard/commit/760fe9cc535c6b4fedf8ddde4819d26868cc8fb5) + 修复 [439e057](https://github.com/3468378873hhh-star/schoolyard/commit/439e057a86d234d3baafd67399230ef29560888c) | 在线版 v1.6.0 核心功能移植到源码（视频/社交动态/通知/搜索中心/智能/草稿/MD3）；修复 videos.url 索引超长 | campus-blog-v2.0.0.zip |
| v1.2.0 | 2026-12-24 19:28 | [3f294bb](https://github.com/3468378873hhh-star/schoolyard/commit/3f294bb751c1c1bd8bf7782d658e3b41ccafdcd9) + [dfea725](https://github.com/3468378873hhh-star/schoolyard/commit/dfea725aa0ff94de495f3399f215138c07338c08) | 云部署版（Render Blueprint + 后端启动自动建表/种子），独立网址上线 | campus-blog-v1.2.0.zip / campus-blog-v1.2.0-云部署版.zip |
| v1.1.0 | 2026-12-24 | （GitHub 仓库创建前，仅本地包） | 首个整理版：补齐表结构/种子账号对齐/环境变量/一键运行（docker-compose） | campus-blog-v1.1.0.zip |

说明：

- v1.1.0 发布时 GitHub 仓库尚未创建，只有本地源码包；其内容已包含在 v1.2.0 commit 中演进。
- 当前推送通道（GitHub 连接器快照推送）只支持 UTF-8 文本文件，不支持二进制 zip 与创建 tag/release，
  因此版本时间轴以本索引 + commit 历史为准；每个 commit 都可在 GitHub 上下载对应版本的源码 zip（Code → Download ZIP 时选择该 commit 浏览后下载）。
