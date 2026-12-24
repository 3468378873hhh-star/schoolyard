<template>
  <div class="article-detail">
    <div class="reading-progress" :style="{ width: readingProgress + '%' }"></div>

    <div v-if="loading" class="empty-tip">加载中...</div>
    <div v-else-if="!article" class="empty-tip">文章不存在或已被删除，<router-link to="/">返回首页</router-link></div>

    <template v-else>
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
          <span>💬 {{ formatCount(article.commentCount ?? comments.length) }}</span>
        </div>

        <div v-if="article.coverImage && !coverFailed" class="article-cover">
          <img :src="article.coverImage" :alt="article.title" loading="eager" decoding="async" @error="coverFailed = true" />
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

        <div class="article-body" v-html="article.content"></div>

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
          <span><i class="legend-dot neutral"></i>中性 {{ sentimentData.neutral }}</span>
          <span><i class="legend-dot negative"></i>负面 {{ sentimentData.negative }}（{{ rateText(sentimentData.negativeRate) }}）</span>
          <span class="sentiment-total">共 {{ sentimentData.total }} 条评论</span>
        </div>
        <p v-if="sentimentData.suggestion" class="sentiment-suggestion">💡 {{ sentimentData.suggestion }}</p>
      </section>

      <!-- 评论区 -->
      <section class="comments-section">
        <h2 class="comments-title">评论（{{ comments.length }}）</h2>

        <div v-if="currentUser" class="comment-form">
          <UserAvatar :avatar="currentUser.avatar" :name="currentUser.nickname || currentUser.username" :size="36" />
          <div class="comment-form-main">
            <textarea v-model="newComment" class="comment-input" rows="3" placeholder="写下你的评论..."></textarea>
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

        <div v-if="commentTree.length" class="comments-list">
          <CommentItem
            v-for="comment in commentTree"
            :key="comment.id"
            :comment="comment"
            :can-reply="!!currentUser"
            @reply="handleReply"
          />
        </div>
        <p v-else class="empty-tip small">还没有评论，来抢沙发吧</p>
      </section>
    </template>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import UserAvatar from '../components/UserAvatar.vue'
import CommentItem from '../components/CommentItem.vue'
import { getArticleById } from '../api/article'
import { getCategories } from '../api/category'
import { getCommentsByArticleId, createComment } from '../api/comment'
import {
  toggleArticleLike,
  toggleArticleFavorite,
  getArticleState,
  getArticleSummary,
  getArticleSentiment,
  followUser,
  unfollowUser,
  getFollowStatus
} from '../api/social'
import { getCurrentUser, formatCount, formatDate, buildCommentTree, copyToClipboard, gradientStyle } from '../utils'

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
const commentSubmitting = ref(false)
const coverFailed = ref(false)

const categoryName = computed(() =>
  categories.value.find((c) => c.id === article.value?.categoryId)?.name || ''
)
const isOwnArticle = computed(() =>
  currentUser.value && article.value && String(currentUser.value.id) === String(article.value.authorId)
)
const commentTree = computed(() => buildCommentTree(comments.value))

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
    loadState(id)
    loadSummary(id)
    loadSentiment(id)
    loadFollowStatus()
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
  try {
    const res = await getCommentsByArticleId(articleId)
    if (res.success) comments.value = res.data || []
  } catch (err) {
    console.error('加载评论失败:', err)
  }
}

const updateReadingProgress = () => {
  const scrollable = document.documentElement.scrollHeight - window.innerHeight
  readingProgress.value = scrollable > 0
    ? Math.min(100, Math.max(0, (window.scrollY / scrollable) * 100))
    : 0
}

onMounted(() => {
  loadArticle(route.params.id)
  loadCategories()
  window.addEventListener('scroll', updateReadingProgress, { passive: true })
  updateReadingProgress()
})

onUnmounted(() => {
  window.removeEventListener('scroll', updateReadingProgress)
})

watch(() => route.params.id, (id) => {
  if (id && route.path.startsWith('/article/')) {
    currentUser.value = getCurrentUser()
    liked.value = false
    favorited.value = false
    following.value = false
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
  try {
    const res = await toggleArticleLike(article.value.id, currentUser.value.id)
    if (res.success && res.data) {
      liked.value = !!res.data.liked
      likeCount.value = res.data.likeCount ?? likeCount.value
    } else {
      ElMessage.error(res.message || '点赞失败')
    }
  } catch {
    ElMessage.error('点赞失败，请稍后再试')
  }
}

const toggleFavorite = async () => {
  if (!article.value || !requireLogin('收藏')) return
  try {
    const res = await toggleArticleFavorite(article.value.id, currentUser.value.id)
    if (res.success && res.data) {
      favorited.value = !!res.data.favorited
      favoriteCount.value = res.data.favoriteCount ?? favoriteCount.value
      ElMessage.success(favorited.value ? '已加入我的收藏' : '已取消收藏')
    } else {
      ElMessage.error(res.message || '收藏失败')
    }
  } catch {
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
  height: 4px;
  background: linear-gradient(90deg, var(--md-primary), var(--md-tertiary));
  z-index: 1100;
  transition: width 0.1s linear;
}
.article-content {
  background: var(--md-surface-container-low);
  padding: 36px;
  border-radius: var(--md-radius-xl);
  margin-bottom: 24px;
}
.article-title {
  font-size: 30px;
  line-height: 1.4;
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
.author-info:hover .author-name {
  color: var(--md-primary);
}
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
  border-radius: var(--md-radius-lg);
}
.cover-fallback {
  height: 220px;
  border-radius: var(--md-radius-lg);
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
  line-height: 1.9;
  color: var(--md-on-surface);
  font-size: 16px;
  word-break: break-word;
}
.article-body :deep(p) {
  margin-bottom: 16px;
}
.article-body :deep(img) {
  max-width: 100%;
  border-radius: var(--md-radius-md);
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
  padding: 11px 24px;
  border: none;
  border-radius: 999px;
  cursor: pointer;
  font-size: 14px;
  font-weight: 600;
  font-family: inherit;
  background: var(--md-surface-container-high);
  color: var(--md-on-surface);
  transition: all 0.2s;
}
.action-btn:hover {
  transform: translateY(-1px);
}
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
@media (max-width: 640px) {
  .article-content,
  .comments-section {
    padding: 22px 18px;
  }
  .article-title {
    font-size: 24px;
  }
}
</style>
