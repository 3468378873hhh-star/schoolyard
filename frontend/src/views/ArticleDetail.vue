<template>
  <div class="article-detail">
    <div class="reading-progress" role="progressbar" aria-label="阅读进度" :aria-valuenow="Math.round(readingProgress)" aria-valuemin="0" aria-valuemax="100" :style="{ width: readingProgress + '%' }"></div>

    <div v-if="loading" class="skeleton-list" aria-label="文章加载中">
      <div class="skeleton-card">
        <div class="skeleton-lines">
          <div class="skeleton-line title"></div>
          <div class="skeleton-line short"></div>
          <div class="skeleton-line"></div>
          <div class="skeleton-line"></div>
          <div class="skeleton-line short"></div>
        </div>
      </div>
    </div>
    <div v-else-if="!article" class="empty-state">
      <div class="empty-state-icon">📭</div>
      <div class="empty-state-title">文章不存在或已被删除</div>
      <p class="empty-state-text">它可能已被作者删除，或链接已经失效。</p>
      <div class="empty-state-actions">
        <router-link to="/" class="btn-primary">返回首页</router-link>
      </div>
    </div>

    <template v-else>
      <!-- 阅读位置恢复提示（v2.6.0）：上次读得较深时出现，可恢复或关闭 -->
      <div v-if="restoreY" class="restore-banner" role="status">
        <span>📖 你上次读到这里附近，要回到上次阅读位置吗？</span>
        <span class="restore-actions">
          <button class="btn-primary small" @click="restorePosition">回到上次阅读位置</button>
          <button class="btn-tonal small" @click="restoreY = 0">关闭</button>
        </span>
      </div>
      <div class="article-content">
        <h1 class="article-title">{{ article.title }}</h1>

        <!-- 作者行 -->
        <div class="author-row">
          <div class="author-info" @click="goChannel">
            <UserAvatar :avatar="article.authorAvatar" :name="article.authorName" :size="44" />
            <div>
              <div class="author-name">{{ article.authorName || '校园作者' }}</div>
              <div class="author-sub">
                {{ formatDate(article.createdAt) }} · 👁 {{ formatCount(article.viewCount) }} 阅读
              </div>
            </div>
          </div>
          <button
            v-if="!isOwnArticle && article.authorId"
            class="btn-primary small subscribe-btn"
            :class="{ subscribed: following }"
            :disabled="followLoading"
            @click="toggleFollow"
          >
            {{ following ? '已关注' : '关注' }}
          </button>
        </div>

        <div class="article-meta">
          <span v-if="categoryName" class="category">{{ categoryName }}</span>
          <span>❤ {{ formatCount(likeCount) }}</span>
          <span>⭐ {{ formatCount(favoriteCount) }}</span>
          <span>💬 {{ article.commentCount != null ? formatCount(article.commentCount) : commentsLoading ? '—' : formatCount(comments.length) }}</span>
          <span class="reading-time">📖 约 {{ readingMinutes }} 分钟 · {{ wordCount }} 字</span>
        </div>

        <div v-if="articleCover(article) && !coverFailed" class="article-cover">
          <img :src="resolveMediaUrl(articleCover(article))" :alt="article.title" loading="eager" decoding="async" @error="coverFailed = true" />
        </div>
        <div v-else class="article-cover cover-fallback" :style="gradientStyle(article.coverGradient, article.id)">
          <span class="cover-fallback-letter">{{ (article.title || '文').charAt(0) }}</span>
        </div>

        <!-- 智能摘要 -->
        <section v-if="summaryData" class="smart-card summary-card">
          <h2 class="smart-title">🧠 智能摘要</h2>
          <p v-if="summaryData.summary" class="summary-text">{{ summaryData.summary }}</p>
          <ul v-if="summaryData.keyPoints && summaryData.keyPoints.length" class="key-points">
            <li v-for="(point, index) in summaryData.keyPoints" :key="index">{{ point }}</li>
          </ul>
          <div v-if="summaryData.keywords && summaryData.keywords.length" class="keyword-row">
            <span
              v-for="kw in summaryData.keywords"
              :key="kw.word"
              class="tag-chip"
              @click="goKeywordSearch(kw.word)"
            >
              {{ kw.word }}<span v-if="kw.count" class="kw-count">×{{ kw.count }}</span>
            </span>
          </div>
        </section>

        <!-- 文章目录（v2.6.0）：由正文 h2/h3 生成，移动端默认收起不遮挡正文 -->
        <nav v-if="toc.length" class="article-toc" aria-label="文章目录">
          <button class="toc-head" :aria-expanded="tocOpen" @click="tocOpen = !tocOpen">
            <span>🧭 文章目录</span>
            <span class="toc-count">{{ toc.length }} 节</span>
            <span class="toc-arrow" :class="{ open: tocOpen }">▾</span>
          </button>
          <ol v-show="tocOpen" class="toc-list">
            <li v-for="item in toc" :key="item.id" :class="{ 'toc-h3': item.level === 3 }">
              <a
                :href="`#${item.id}`"
                :class="{ active: activeTocId === item.id }"
                @click.prevent="scrollToHeading(item.id)"
              >{{ item.text }}</a>
            </li>
          </ol>
        </nav>

        <div ref="bodyRef" class="article-body" v-html="safeContent"></div>

        <div class="article-actions">
          <button class="action-btn like-btn" :class="{ active: liked }" @click="toggleLike">
            {{ liked ? '❤️' : '🤍' }} 点赞 ({{ formatCount(likeCount) }})
          </button>
          <button class="action-btn favorite-btn" :class="{ active: favorited }" @click="toggleFavorite">
            {{ favorited ? '⭐' : '☆' }} {{ favorited ? '已收藏' : '收藏' }}
            <span v-if="favoriteCount">({{ formatCount(favoriteCount) }})</span>
          </button>
          <button class="action-btn share-btn" @click="handleShare">🔗 分享</button>
        </div>
      </div>

      <!-- 评论情感洞察 -->
      <section v-if="sentimentData && sentimentData.total > 0" class="smart-card sentiment-card">
        <h2 class="smart-title">💬 评论情感洞察</h2>
        <div class="sentiment-bar">
          <div class="sentiment-segment positive" :style="{ width: percent(sentimentData.positive) + '%' }"></div>
          <div class="sentiment-segment neutral" :style="{ width: percent(sentimentData.neutral) + '%' }"></div>
          <div class="sentiment-segment negative" :style="{ width: percent(sentimentData.negative) + '%' }"></div>
        </div>
        <div class="sentiment-legend">
          <span><i class="legend-dot positive"></i>正面 {{ sentimentData.positive }}（{{ rateText(sentimentData.positiveRate) }}）</span>
          <span><i class="legend-dot neutral"></i>中性 {{ sentimentData.neutral }}（{{ sentimentData.neutralRate != null ? rateText(sentimentData.neutralRate) : percent(sentimentData.neutral) + '%' }}）</span>
          <span><i class="legend-dot negative"></i>负面 {{ sentimentData.negative }}（{{ rateText(sentimentData.negativeRate) }}）</span>
          <span class="sentiment-total">共 {{ sentimentData.total }} 条评论</span>
        </div>
        <p v-if="sentimentData.suggestion" class="sentiment-suggestion">💡 {{ sentimentData.suggestion }}</p>
      </section>

      <!-- 评论区 -->
      <section class="comments-section">
        <div class="comments-head">
          <h2 class="comments-title">评论<template v-if="!commentsLoading">（{{ comments.length }}）</template></h2>
          <div class="comment-tools" role="group" aria-label="评论排序与筛选">
            <button class="tool-chip" :class="{ active: commentSort === 'latest' }" @click="setCommentSort('latest')">最新</button>
            <button class="tool-chip" :class="{ active: commentSort === 'hot' }" @click="setCommentSort('hot')">最热</button>
            <button class="tool-chip" :class="{ active: onlyAuthor }" :aria-pressed="onlyAuthor" @click="onlyAuthor = !onlyAuthor">只看作者</button>
          </div>
        </div>

        <div v-if="currentUser" class="comment-form">
          <UserAvatar :avatar="currentUser.avatar" :name="currentUser.nickname || currentUser.username" :size="36" />
          <div class="comment-form-main">
            <textarea v-model="newComment" class="comment-input" rows="3" placeholder="写下你的评论...（草稿会自动保存）"></textarea>
            <div class="comment-form-actions">
              <button class="btn-primary small" :disabled="commentSubmitting || !newComment.trim()" @click="submitComment()">
                {{ commentSubmitting ? '发表中...' : '发表评论' }}
              </button>
            </div>
          </div>
        </div>
        <div v-else class="login-tip">
          <router-link to="/login">请先登录</router-link> 后发表评论
        </div>

        <div v-if="commentsLoading" class="skeleton-list" aria-label="评论加载中">
          <div v-for="n in 2" :key="n" class="skeleton-card">
            <div class="skeleton-lines">
              <div class="skeleton-line short"></div>
              <div class="skeleton-line"></div>
            </div>
          </div>
        </div>
        <div v-else-if="commentTree.length" class="comments-list">
          <CommentItem
            v-for="comment in commentTree"
            :key="comment.id"
            :comment="comment"
            :can-reply="!!currentUser"
            :author-id="article.authorId"
            :can-pin="canPinComments"
            :highlight-id="highlightCommentId"
            @reply="handleReply"
            @pin="handlePin"
          />
        </div>
        <p v-else class="empty-tip small">{{ onlyAuthor ? '作者还没有发表评论' : '还没有评论，来抢沙发吧' }}</p>
      </section>

      <!-- 相关推荐（v2.5.0）：同分类/共同标签 -->
      <section class="related-section">
        <h2 class="section-heading">📚 相关推荐</h2>
        <div v-if="relatedLoading" class="skeleton-list" aria-label="相关推荐加载中">
          <div v-for="n in 2" :key="n" class="skeleton-card">
            <div class="skeleton-cover"></div>
            <div class="skeleton-lines">
              <div class="skeleton-line title"></div>
              <div class="skeleton-line short"></div>
            </div>
          </div>
        </div>
        <div v-else-if="relatedArticles.length" class="related-list">
          <ArticleCard
            v-for="item in relatedArticles"
            :key="item.id"
            :article="item"
            :category-name="getCategoryName(item.categoryId)"
          />
        </div>
        <p v-else class="empty-tip small">暂无相关文章，去首页看看最新内容吧</p>
      </section>
    </template>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, watch, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
// ElMessage/ElMessageBox 由 unplugin-auto-import + ElementPlusResolver 按需注入（v2.6.0）
import UserAvatar from '../components/UserAvatar.vue'
import CommentItem from '../components/CommentItem.vue'
import ArticleCard from '../components/ArticleCard.vue'
import { getArticleById } from '../api/article'
import { getCategories } from '../api/category'
import { getCommentsByArticleId, createComment, pinComment } from '../api/comment'
import {
  toggleArticleLike,
  toggleArticleFavorite,
  getArticleState,
  getArticleSummary,
  getArticleSentiment,
  getRelatedArticles,
  followUser,
  unfollowUser,
  getFollowStatus
} from '../api/social'
import { getCurrentUser, formatCount, formatDate, buildCommentTree, copyToClipboard, gradientStyle, sanitizeHtml, resolveMediaUrl, articleCover } from '../utils'

const route = useRoute()
const router = useRouter()
const article = ref(null)
const categories = ref([])
const comments = ref([])
const newComment = ref('')
const currentUser = ref(getCurrentUser())
const readingProgress = ref(0)
const loading = ref(true)
const liked = ref(false)
const favorited = ref(false)
const following = ref(false)
const followLoading = ref(false)
const likeCount = ref(0)
const favoriteCount = ref(0)
const summaryData = ref(null)
const sentimentData = ref(null)
const commentsLoading = ref(true)
const relatedArticles = ref([])
const relatedLoading = ref(true)
const commentSubmitting = ref(false)
const coverFailed = ref(false)
// v2.6.0 阅读体验：目录 / 阅读时间 / 位置恢复
const bodyRef = ref(null)
const toc = ref([])
const tocOpen = ref(typeof window !== 'undefined' && window.innerWidth > 768)
const activeTocId = ref('')
const restoreY = ref(0)
let savePosTimer = 0

const categoryName = computed(() =>
  categories.value.find((c) => c.id === article.value?.categoryId)?.name || ''
)
const isOwnArticle = computed(() =>
  currentUser.value && article.value && String(currentUser.value.id) === String(article.value.authorId)
)
// 评论体验（v2.7.0）：排序 最新/最热、只看作者、置顶恒在前、通知直达高亮
const commentSort = ref('latest')
const onlyAuthor = ref(false)
const highlightCommentId = computed(() => route.query.commentId || null)
const canPinComments = computed(
  () =>
    !!currentUser.value &&
    !!article.value &&
    (String(currentUser.value.id) === String(article.value.authorId) ||
      currentUser.value.role === 1)
)
const commentTree = computed(() => {
  let list = comments.value
  if (onlyAuthor.value && article.value?.authorId != null) {
    list = list.filter((c) => String(c.userId) === String(article.value.authorId))
  }
  const tree = buildCommentTree(list)
  const replyCount = (node) =>
    (node.children || []).reduce((sum, c) => sum + 1 + replyCount(c), 0)
  tree.sort((a, b) => {
    const pa = a.pinned ? 1 : 0
    const pb = b.pinned ? 1 : 0
    if (pa !== pb) return pb - pa
    if (commentSort.value === 'hot') {
      const ha = (a.likeCount || 0) * 2 + replyCount(a)
      const hb = (b.likeCount || 0) * 2 + replyCount(b)
      if (ha !== hb) return hb - ha
    }
    return new Date(b.createdAt || 0) - new Date(a.createdAt || 0)
  })
  // 子回复保持时间正序（对话顺序）
  const sortChildren = (nodes) => {
    nodes.forEach((n) => {
      n.children?.sort((x, y) => new Date(x.createdAt || 0) - new Date(y.createdAt || 0))
      if (n.children) sortChildren(n.children)
    })
  }
  sortChildren(tree)
  return tree
})
const setCommentSort = (sort) => {
  commentSort.value = sort
}
const handlePin = async (comment) => {
  try {
    const res = await pinComment(comment.id, !comment.pinned)
    if (res.success) {
      ElMessage.success(comment.pinned ? '已取消置顶' : '评论已置顶')
      await loadComments(article.value.id)
    } else {
      ElMessage.error(res.message || '操作失败')
    }
  } catch {
    ElMessage.error('操作失败，请稍后再试')
  }
}
// 正文渲染前白名单净化（覆盖存量数据，防存储型 XSS）
const safeContent = computed(() => sanitizeHtml(article.value?.content || ''))
const getCategoryName = (categoryId) =>
  categories.value.find((c) => c.id === categoryId)?.name || ''

// 预计阅读时间：中文字符数 / 400 字每分钟，至少 1 分钟
const plainText = computed(() =>
  (article.value?.content || '').replace(/<[^>]+>/g, ' ').replace(/&nbsp;/g, ' ')
)
const wordCount = computed(() => (plainText.value.match(/[\u4e00-\u9fff]/g) || []).length)
const readingMinutes = computed(() => Math.max(1, Math.ceil(wordCount.value / 400)))

// 正文渲染后：生成目录锚点 + 给代码块加复制按钮
const enhanceBody = async () => {
  await nextTick()
  const root = bodyRef.value
  toc.value = []
  activeTocId.value = ''
  if (!root) return
  const headings = root.querySelectorAll('h2, h3')
  toc.value = Array.from(headings)
    .map((el, i) => {
      const text = (el.textContent || '').trim()
      if (!text) return null
      if (!el.id) el.id = `article-heading-${i}`
      el.classList.add('article-heading-anchor')
      return { id: el.id, text, level: el.tagName === 'H3' ? 3 : 2 }
    })
    .filter(Boolean)
  root.querySelectorAll('pre').forEach((pre) => {
    if (pre.querySelector('.code-copy-btn')) return
    pre.classList.add('code-block')
    const btn = document.createElement('button')
    btn.type = 'button'
    btn.className = 'code-copy-btn'
    btn.textContent = '复制'
    btn.setAttribute('aria-label', '复制代码')
    btn.addEventListener('click', async () => {
      const code = pre.querySelector('code')?.textContent ?? pre.textContent ?? ''
      const ok = await copyToClipboard(code.replace(/复制$/, '').trimEnd())
      btn.textContent = ok ? '已复制 ✓' : '复制失败'
      window.setTimeout(() => { btn.textContent = '复制' }, 1600)
    })
    pre.appendChild(btn)
  })
  updateReadingProgress()
}

const scrollToHeading = (id) => {
  const el = document.getElementById(id)
  if (!el) return
  const top = el.getBoundingClientRect().top + window.scrollY - 90
  window.scrollTo({ top, behavior: 'smooth' })
  activeTocId.value = id
  if (window.innerWidth <= 768) tocOpen.value = false
}

// 阅读位置：localStorage 按文章 id 存滚动位置
const posKey = (id) => `campus-blog-reading-pos:${id}`
const savePosition = () => {
  const id = article.value?.id ?? route.params.id
  if (!id) return
  try {
    if (window.scrollY > 600) {
      localStorage.setItem(posKey(id), JSON.stringify({ y: Math.round(window.scrollY), at: Date.now() }))
    } else {
      localStorage.removeItem(posKey(id))
    }
  } catch { /* 隐私模式等场景忽略 */ }
}
const checkRestore = (id) => {
  restoreY.value = 0
  try {
    const raw = localStorage.getItem(posKey(id))
    if (!raw) return
    const { y } = JSON.parse(raw)
    // 位置较深（超过一屏半）才提示，避免打扰
    if (y > Math.max(800, window.innerHeight * 1.5)) restoreY.value = y
  } catch { /* 忽略损坏数据 */ }
}
const restorePosition = () => {
  window.scrollTo({ top: restoreY.value, behavior: 'smooth' })
  restoreY.value = 0
}

const percent = (value) => {
  const total = sentimentData.value?.total || 0
  return total > 0 ? Math.round(((value || 0) / total) * 100) : 0
}
const rateText = (rate) => {
  if (rate == null) return '0%'
  const value = rate <= 1 ? rate * 100 : rate
  return `${Math.round(value)}%`
}

const loadArticle = async (id) => {
  loading.value = true
  article.value = null
  summaryData.value = null
  sentimentData.value = null
  comments.value = []
  commentsLoading.value = true
  relatedArticles.value = []
  relatedLoading.value = true
  try {
    const res = await getArticleById(id, currentUser.value?.id)
    if (res.success && res.data) {
      article.value = res.data
      likeCount.value = res.data.likeCount || 0
      favoriteCount.value = res.data.favoriteCount || 0
    }
  } catch (err) {
    console.error('加载文章失败:', err)
  } finally {
    loading.value = false
  }
  if (article.value) {
    enhanceBody()
    checkRestore(id)
    loadState(id)
    loadSummary(id)
    loadSentiment(id)
    loadFollowStatus()
    loadRelated(id)
  } else {
    relatedLoading.value = false
  }
  loadComments(id)
}

const loadState = async (id) => {
  if (!currentUser.value) return
  try {
    const res = await getArticleState(id, currentUser.value.id)
    if (res.success && res.data) {
      liked.value = !!res.data.liked
      favorited.value = !!res.data.favorited
    }
  } catch (err) {
    console.error('加载点赞/收藏状态失败:', err)
  }
}

const loadSummary = async (id) => {
  try {
    const res = await getArticleSummary(id)
    if (res.success && res.data && (res.data.summary || res.data.keyPoints?.length)) {
      summaryData.value = res.data
    }
  } catch (err) {
    console.error('加载智能摘要失败:', err)
  }
}

const loadSentiment = async (id) => {
  try {
    const res = await getArticleSentiment(id)
    if (res.success && res.data) sentimentData.value = res.data
  } catch (err) {
    console.error('加载情感洞察失败:', err)
  }
}

const loadFollowStatus = async () => {
  if (!currentUser.value || !article.value?.authorId || isOwnArticle.value) return
  try {
    const res = await getFollowStatus(article.value.authorId, currentUser.value.id)
    if (res.success) following.value = !!res.data
  } catch (err) {
    console.error('加载关注状态失败:', err)
  }
}

const loadCategories = async () => {
  try {
    const res = await getCategories()
    if (res.success) categories.value = res.data || []
  } catch (err) {
    console.error('加载分类失败:', err)
  }
}

const loadComments = async (articleId) => {
  commentsLoading.value = true
  try {
    const res = await getCommentsByArticleId(articleId)
    if (res.success) comments.value = res.data || []
  } catch (err) {
    console.error('加载评论失败:', err)
  } finally {
    commentsLoading.value = false
  }
  // 通知点击直达（v2.7.0）：定位并高亮目标评论
  if (highlightCommentId.value) {
    await nextTick()
    document
      .getElementById(`comment-${highlightCommentId.value}`)
      ?.scrollIntoView({ behavior: 'smooth', block: 'center' })
  }
}

// 评论草稿自动保存（v2.7.0）：按文章+用户存 localStorage，发表后清除
const commentDraftKey = () =>
  `campus-blog-comment-draft:${route.params.id}:${currentUser.value?.id ?? 'guest'}`
const restoreCommentDraft = () => {
  try {
    newComment.value = localStorage.getItem(commentDraftKey()) || ''
  } catch {
    newComment.value = ''
  }
}
watch(newComment, (v) => {
  try {
    if (v.trim()) localStorage.setItem(commentDraftKey(), v)
    else localStorage.removeItem(commentDraftKey())
  } catch { /* 忽略 */ }
})

const loadRelated = async (id) => {
  relatedLoading.value = true
  try {
    const res = await getRelatedArticles(id, 4)
    if (res.success) {
      relatedArticles.value = (res.data || []).filter((a) => String(a.id) !== String(id))
    }
  } catch (err) {
    console.error('加载相关推荐失败:', err)
  } finally {
    relatedLoading.value = false
  }
}

const updateReadingProgress = () => {
  const scrollable = document.documentElement.scrollHeight - window.innerHeight
  readingProgress.value = scrollable > 0
    ? Math.min(100, Math.max(0, (window.scrollY / scrollable) * 100))
    : 0
  // 目录滚动高亮：取最后一个已越过视口上方的标题
  if (toc.value.length) {
    let currentId = ''
    for (const item of toc.value) {
      const el = document.getElementById(item.id)
      if (el && el.getBoundingClientRect().top <= 140) currentId = item.id
      else break
    }
    activeTocId.value = currentId
  }
  // 节流保存阅读位置
  if (!savePosTimer) {
    savePosTimer = window.setTimeout(() => { savePosTimer = 0; savePosition() }, 500)
  }
}

onMounted(() => {
  restoreCommentDraft()
  loadArticle(route.params.id)
  loadCategories()
  window.addEventListener('scroll', updateReadingProgress, { passive: true })
  updateReadingProgress()
})

onUnmounted(() => {
  window.removeEventListener('scroll', updateReadingProgress)
  if (savePosTimer) window.clearTimeout(savePosTimer)
  savePosition()
})

watch(() => route.params.id, (id) => {
  if (id && route.path.startsWith('/article/')) {
    currentUser.value = getCurrentUser()
    restoreCommentDraft()
    onlyAuthor.value = false
    liked.value = false
    favorited.value = false
    following.value = false
    restoreY.value = 0
    toc.value = []
    loadArticle(id)
  }
})

const requireLogin = (action) => {
  if (currentUser.value) return true
  ElMessage.warning(`请先登录后再${action}`)
  router.push('/login')
  return false
}

const toggleLike = async () => {
  if (!article.value || !requireLogin('点赞')) return
  // 乐观反馈（v2.7.0）：先本地切换，失败回滚，成功以服务端计数校准
  const prevLiked = liked.value
  const prevCount = likeCount.value
  liked.value = !prevLiked
  likeCount.value = Math.max(0, prevCount + (liked.value ? 1 : -1))
  try {
    const res = await toggleArticleLike(article.value.id, currentUser.value.id)
    if (res.success && res.data) {
      liked.value = !!res.data.liked
      likeCount.value = res.data.likeCount ?? likeCount.value
    } else {
      liked.value = prevLiked
      likeCount.value = prevCount
      ElMessage.error(res.message || '点赞失败')
    }
  } catch {
    liked.value = prevLiked
    likeCount.value = prevCount
    ElMessage.error('点赞失败，请稍后再试')
  }
}

const toggleFavorite = async () => {
  if (!article.value || !requireLogin('收藏')) return
  const prevFavorited = favorited.value
  const prevCount = favoriteCount.value
  favorited.value = !prevFavorited
  favoriteCount.value = Math.max(0, prevCount + (favorited.value ? 1 : -1))
  try {
    const res = await toggleArticleFavorite(article.value.id, currentUser.value.id)
    if (res.success && res.data) {
      favorited.value = !!res.data.favorited
      favoriteCount.value = res.data.favoriteCount ?? favoriteCount.value
      ElMessage.success(favorited.value ? '已加入我的收藏' : '已取消收藏')
    } else {
      favorited.value = prevFavorited
      favoriteCount.value = prevCount
      ElMessage.error(res.message || '收藏失败')
    }
  } catch {
    favorited.value = prevFavorited
    favoriteCount.value = prevCount
    ElMessage.error('收藏失败，请稍后再试')
  }
}

const toggleFollow = async () => {
  if (!requireLogin('关注作者') || followLoading.value) return
  followLoading.value = true
  try {
    const res = following.value
      ? await unfollowUser(article.value.authorId, currentUser.value.id)
      : await followUser(article.value.authorId, currentUser.value.id)
    if (res.success) {
      following.value = !following.value
      ElMessage.success(following.value ? '关注成功' : '已取消关注')
    } else {
      ElMessage.error(res.message || '操作失败，请稍后再试')
    }
  } catch {
    ElMessage.error('操作失败，请稍后再试')
  } finally {
    followLoading.value = false
  }
}

const handleShare = async () => {
  const copied = await copyToClipboard(window.location.href)
  ElMessage.success(copied ? '链接已复制，快分享给同学吧' : `分享链接：${window.location.href}`)
}

const submitComment = async (parentId = 0, content = null) => {
  const text = (content ?? newComment.value).trim()
  if (!text || !requireLogin('评论')) return
  commentSubmitting.value = true
  try {
    const res = await createComment({
      articleId: article.value.id,
      userId: currentUser.value.id,
      content: text,
      parentId
    })
    if (res.success) {
      if (content == null) newComment.value = ''
      await loadComments(article.value.id)
      loadSentiment(article.value.id)
    } else {
      ElMessage.error(res.message || '发表评论失败')
    }
  } catch {
    ElMessage.error('发表评论失败，请稍后再试')
  } finally {
    commentSubmitting.value = false
  }
}

const handleReply = async ({ parentId, content, done }) => {
  await submitComment(parentId, content)
  if (done) done()
}

const goChannel = () => {
  if (article.value?.authorId) router.push(`/channel/${article.value.authorId}`)
}

const goKeywordSearch = (word) => {
  router.push({ path: '/search', query: { keyword: word } })
}
</script>

<style scoped>
.article-detail {
  max-width: 860px;
  margin: 0 auto;
}
.reading-progress {
  position: fixed;
  top: 0;
  left: 0;
  height: 3px;
  border-radius: 0 var(--md-radius-full) var(--md-radius-full) 0;
  background: var(--v3-accent);
  box-shadow: 0 1px 8px color-mix(in srgb, var(--md-primary) 55%, transparent);
  z-index: 1100;
  transition: width 0.1s linear;
}
.article-content {
  background: var(--md-surface-container-low);
  border: 1px solid color-mix(in srgb, var(--md-outline-variant) 55%, transparent);
  box-shadow: var(--md-shadow-1);
  padding: 40px;
  border-radius: var(--md-radius-xl);
  margin-bottom: 24px;
}
.article-title {
  font-size: clamp(30px, 4.6vw, 44px);
  font-weight: 900;
  letter-spacing: -0.025em;
  line-height: 1.22;
  color: var(--md-on-surface);
  margin-bottom: 20px;
}
.author-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}
.author-info {
  display: flex;
  align-items: center;
  gap: 12px;
  cursor: pointer;
}
.author-name {
  font-weight: 700;
  font-size: 16px;
  color: var(--md-on-surface);
}
.author-info:hover .author-name { text-decoration: underline; text-underline-offset: 3px; }
.author-sub {
  font-size: 13px;
  color: var(--md-on-surface-variant);
  margin-top: 2px;
}
.subscribe-btn.subscribed {
  background: var(--md-surface-container-highest);
  color: var(--md-on-surface);
}
.article-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 16px;
  color: var(--md-on-surface-variant);
  font-size: 13px;
  margin-bottom: 22px;
}
.category {
  background: var(--md-secondary-container);
  color: var(--md-on-secondary-container);
  padding: 4px 13px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
}
.article-cover {
  margin-bottom: 24px;
}
.article-cover img {
  width: 100%;
  max-height: 420px;
  object-fit: cover;
  object-position: center 38%;
  border-radius: var(--md-radius-xl);
  box-shadow: var(--md-shadow-1);
}
.cover-fallback {
  height: 220px;
  border-radius: var(--md-radius-xl);
  display: flex;
  align-items: center;
  justify-content: center;
}
.cover-fallback-letter {
  font-size: 72px;
  font-weight: 800;
  color: rgba(255, 255, 255, 0.85);
}
.smart-card {
  background: var(--md-primary-container);
  color: var(--md-on-primary-container);
  border-radius: var(--md-radius-lg);
  padding: 20px 22px;
  margin-bottom: 24px;
}
.smart-title {
  font-size: 16px;
  margin-bottom: 12px;
}
.summary-text {
  line-height: 1.8;
  font-size: 15px;
}
.key-points {
  margin-top: 12px;
  padding-left: 20px;
  line-height: 1.8;
  font-size: 14px;
}
.keyword-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 14px;
}
.kw-count {
  opacity: 0.7;
  margin-left: 4px;
  font-size: 11px;
}
.article-body {
  max-width: 72ch;
  margin: 0 auto;
  line-height: 1.8;
  color: var(--md-on-surface);
  font-size: 16.5px;
  word-break: break-word;
  overflow-wrap: anywhere;
}
.article-body :deep(p) {
  margin-bottom: 1.1em;
}
.article-body :deep(h1),
.article-body :deep(h2),
.article-body :deep(h3),
.article-body :deep(h4) {
  line-height: 1.4;
  font-weight: 800;
  margin: 1.6em 0 0.7em;
}
.article-body :deep(h1) { font-size: 26px; }
.article-body :deep(h2) {
  font-size: 22px;
  padding-left: 12px;
  border-left: 5px solid var(--v3-accent);
}
.article-body :deep(h3) { font-size: 19px; }
.article-body :deep(h4) { font-size: 17px; }
.article-body :deep(a) {
  color: var(--md-primary);
  text-decoration: underline;
  text-underline-offset: 3px;
  text-decoration-color: var(--v3-accent); text-decoration-thickness: 2px;
}
.article-body :deep(a:hover) { text-decoration-color: var(--md-primary); }
.article-body :deep(blockquote) {
  margin: 1.4em 0;
  padding: 14px 20px;
  border-left: 4px solid var(--md-tertiary);
  border-radius: 0 var(--md-radius-md) var(--md-radius-md) 0;
  background: var(--md-tertiary-container);
  color: var(--md-on-tertiary-container);
}
.article-body :deep(blockquote p:last-child) { margin-bottom: 0; }
.article-body :deep(code) {
  font-family: var(--md-font-mono);
  font-size: 0.88em;
  background: var(--md-surface-container-high);
  border-radius: var(--md-radius-xs);
  padding: 2px 6px;
}
.article-body :deep(pre) {
  margin: 1.4em 0;
  padding: 18px 20px;
  border-radius: var(--md-radius-lg);
  background: var(--md-surface-container-high);
  overflow-x: auto;
  -webkit-overflow-scrolling: touch;
  line-height: 1.65;
}
.article-body :deep(pre code) {
  background: transparent;
  padding: 0;
  font-size: 13.5px;
}
.article-body :deep(ul),
.article-body :deep(ol) {
  margin: 0 0 1.1em;
  padding-left: 1.6em;
}
.article-body :deep(li) { margin-bottom: 0.4em; }
.article-body :deep(hr) {
  border: none;
  height: 1px;
  margin: 2em auto;
  width: 55%;
  background: linear-gradient(90deg, transparent, var(--md-outline-variant), transparent);
}
.article-body :deep(table) {
  width: 100%;
  border-collapse: collapse;
  margin: 1.4em 0;
  font-size: 14.5px;
  display: block;
  overflow-x: auto;
}
.article-body :deep(th),
.article-body :deep(td) {
  border: 1px solid var(--md-outline-variant);
  padding: 9px 13px;
  text-align: left;
}
.article-body :deep(th) { background: var(--md-surface-container); }
.article-body :deep(img) {
  max-width: 100%;
  height: auto;
  border-radius: var(--md-radius-lg);
  box-shadow: var(--md-shadow-1);
  margin: 0.6em 0;
}
.article-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 32px;
  padding-top: 22px;
  border-top: 1px solid var(--md-outline-variant);
}
.action-btn {
  min-height: var(--md-touch);
  padding: 11px 24px;
  border: 1px solid color-mix(in srgb, var(--md-outline-variant) 60%, transparent);
  border-radius: var(--md-radius-full);
  cursor: pointer;
  font-size: 14px;
  font-weight: 700;
  font-family: inherit;
  background: var(--md-surface-container-high);
  color: var(--md-on-surface);
  transition: transform var(--md-motion-fast), box-shadow var(--md-motion-fast), background-color var(--md-motion-fast);
}
.action-btn:hover {
  transform: translateY(-1px);
  box-shadow: var(--md-shadow-1);
}
.action-btn:active { transform: scale(0.97); }
.like-btn.active {
  background: var(--md-tertiary-container);
  color: var(--md-on-tertiary-container);
}
.favorite-btn.active {
  background: #fff3c4;
  color: #6d5200;
}
html.dark .favorite-btn.active {
  background: #5c4a12;
  color: #ffe082;
}
.sentiment-card {
  background: var(--md-surface-container-low);
  color: var(--md-on-surface);
}
.sentiment-bar {
  display: flex;
  height: 14px;
  border-radius: 999px;
  overflow: hidden;
  background: var(--md-surface-container-highest);
}
.sentiment-segment {
  height: 100%;
  transition: width 0.4s;
}
.sentiment-segment.positive { background: #43a047; }
.sentiment-segment.neutral { background: #bdbdbd; }
.sentiment-segment.negative { background: #e53935; }
.sentiment-legend {
  display: flex;
  flex-wrap: wrap;
  gap: 18px;
  margin-top: 12px;
  font-size: 13px;
  color: var(--md-on-surface-variant);
}
.legend-dot {
  display: inline-block;
  width: 10px;
  height: 10px;
  border-radius: 50%;
  margin-right: 6px;
}
.legend-dot.positive { background: #43a047; }
.legend-dot.neutral { background: #bdbdbd; }
.legend-dot.negative { background: #e53935; }
.sentiment-total {
  margin-left: auto;
}
.sentiment-suggestion {
  margin-top: 12px;
  font-size: 14px;
  line-height: 1.7;
  color: var(--md-on-surface);
}
.comments-section {
  background: var(--md-surface-container-low);
  border: 1px solid color-mix(in srgb, var(--md-outline-variant) 55%, transparent);
  box-shadow: var(--md-shadow-1);
  padding: 30px 36px;
  border-radius: var(--md-radius-xl);
}
.comments-title {
  font-size: 20px;
  margin-bottom: 20px;
  color: var(--md-on-surface);
}
.comment-form {
  display: flex;
  gap: 12px;
  margin-bottom: 12px;
}
.comment-form-main {
  flex: 1;
}
.comment-input {
  width: 100%;
  padding: 13px 16px;
  border: 1px solid var(--md-outline-variant);
  border-radius: var(--md-radius-md);
  background: var(--md-surface-container-lowest);
  color: var(--md-on-surface);
  resize: vertical;
  font-size: 14px;
  outline: none;
  font-family: inherit;
}
.comment-input:focus {
  border-color: var(--md-primary);
  box-shadow: var(--md-focus-ring);
}
.comment-form-actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 8px;
}
.login-tip {
  margin-bottom: 12px;
  color: var(--md-on-surface-variant);
}
.empty-tip.small {
  padding: 24px;
}
.related-section {
  margin-top: 8px;
}
.related-list {
  display: grid;
  gap: 16px;
}
.restore-banner {
  display: flex; align-items: center; justify-content: space-between;
  gap: 14px; flex-wrap: wrap;
  padding: 14px 18px; margin-bottom: 18px;
  border-radius: var(--md-radius-lg);
  background: var(--md-primary-container);
  color: var(--md-on-primary-container);
  font-size: 14px; font-weight: 600;
  box-shadow: var(--md-shadow-1);
  animation: card-in var(--md-motion) var(--md-ease-out) both;
}
.restore-actions { display: inline-flex; gap: 10px; flex-wrap: wrap; }
.reading-time { font-weight: 700; color: var(--md-primary); }
.article-toc {
  margin: 0 auto 26px;
  max-width: 72ch;
  border: 1px solid color-mix(in srgb, var(--md-outline-variant) 60%, transparent);
  border-radius: var(--md-radius-lg);
  background: var(--md-surface-container);
  overflow: hidden;
}
.toc-head {
  width: 100%;
  display: flex; align-items: center; gap: 10px;
  min-height: 48px; padding: 12px 18px;
  border: none; background: transparent; cursor: pointer;
  font-family: inherit; font-size: 15px; font-weight: 800;
  color: var(--md-on-surface); text-align: left;
}
.toc-count { font-size: 12px; font-weight: 600; color: var(--md-on-surface-variant); }
.toc-arrow { margin-left: auto; transition: transform var(--md-motion-fast); color: var(--md-on-surface-variant); }
.toc-arrow.open { transform: rotate(180deg); }
.toc-list { list-style: none; padding: 4px 12px 14px; display: grid; gap: 2px; }
.toc-list a {
  display: block;
  padding: 8px 12px;
  border-radius: var(--md-radius-sm);
  border-left: 3px solid transparent;
  color: var(--md-on-surface-variant);
  text-decoration: none;
  font-size: 14px; line-height: 1.5;
  transition: background-color var(--md-motion-fast), color var(--md-motion-fast), border-color var(--md-motion-fast);
}
.toc-list .toc-h3 a { padding-left: 30px; font-size: 13.5px; }
.toc-list a:hover { background: var(--md-state-hover); color: var(--md-on-surface); }
.toc-list a.active {
  background: color-mix(in srgb, var(--md-primary) 12%, transparent);
  border-left-color: var(--md-primary);
  color: var(--md-primary);
  font-weight: 700;
}
.article-body :deep(.article-heading-anchor) { scroll-margin-top: 90px; }
.article-body :deep(pre.code-block) { position: relative; padding-top: 44px; }
.article-body :deep(.code-copy-btn) {
  position: absolute; top: 10px; right: 12px;
  min-height: 30px; padding: 4px 14px;
  border: 1px solid color-mix(in srgb, var(--md-outline-variant) 70%, transparent);
  border-radius: var(--md-radius-full);
  background: var(--md-glass-strong);
  color: var(--md-on-surface-variant);
  font-family: inherit; font-size: 12px; font-weight: 700;
  cursor: pointer;
  transition: color var(--md-motion-fast), transform var(--md-motion-fast);
}
.article-body :deep(.code-copy-btn:hover) { color: var(--md-primary); }
.article-body :deep(.code-copy-btn:active) { transform: scale(0.95); }
@media (max-width: 640px) {
  .article-content,
  .comments-section {
    padding: 22px 18px;
  }
  .article-title {
    font-size: 24px;
  }
}
.comments-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}
.comments-head .comments-title { margin-bottom: 0; }
.comment-tools { display: flex; gap: 8px; flex-wrap: wrap; }
.tool-chip {
  border: 1px solid var(--md-outline-variant);
  background: var(--md-surface-container-low);
  color: var(--md-on-surface-variant);
  border-radius: var(--md-radius-full);
  padding: 7px 16px;
  min-height: 40px;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  font-family: inherit;
  transition: background-color var(--md-motion-fast), transform var(--md-motion-fast);
}
.tool-chip.active {
  background: var(--md-secondary-container);
  color: var(--md-on-secondary-container);
  border-color: transparent;
}
.tool-chip:active { transform: scale(0.94); background: var(--md-state-press); }
.action-btn:active { transform: scale(0.96); }

/* v3.0.0 编辑式细节 */
.article-meta { font-family: var(--md-font-mono); font-size: 11.5px; letter-spacing: 0.06em; text-transform: uppercase; padding: 14px 0; border-top: 1px solid var(--v3-line); border-bottom: 1px solid var(--v3-line); }
.category { background: var(--v3-ink); color: var(--v3-bg); font-weight: 800; }
html.dark .category { background: var(--v3-accent); color: #111110; }
.article-content, .comments-section { border-color: var(--v3-line); border-radius: 28px; }

</style>
