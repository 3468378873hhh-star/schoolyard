<template>
  <div class="video-detail-page">
    <div v-if="loading" class="skeleton-list" aria-label="视频加载中">
      <div class="skeleton-video">
        <div class="skeleton-cover"></div>
        <div class="skeleton-lines">
          <div class="skeleton-line title"></div>
          <div class="skeleton-line short"></div>
        </div>
      </div>
    </div>
    <div v-else-if="!video" class="empty-state">
      <div class="empty-state-icon">📭</div>
      <div class="empty-state-title">视频不存在或已被删除</div>
      <p class="empty-state-text">它可能已被作者删除，或链接已经失效。</p>
      <div class="empty-state-actions">
        <router-link to="/videos" class="btn-primary">返回视频列表</router-link>
      </div>
    </div>
    <div v-else class="detail-layout">
      <div class="detail-main">
        <!-- 播放器 -->
        <div class="player-wrap" :class="{ short: isShort && !isLandscape }" :style="playerStyle">
          <!-- mp4/webm 直链走后端流代理（源站国内常无法直连），B站/YouTube 嵌入不变 -->
          <template v-if="isDirectVideo">
            <video
              v-if="!playError"
              :key="playerKey"
              class="player"
              :src="streamUrl"
              controls
              playsinline
              :poster="posterUrl || undefined"
              preload="metadata"
              @loadedmetadata="onLoadedMetadata"
              @error="onPlayError"
            ></video>
            <div v-else class="player player-fallback play-error" :style="gradientStyle(video.coverGradient, video.id)">
              <p class="play-error-text">视频加载失败，可能是源站暂时不可用</p>
              <div class="play-error-actions">
                <button class="fallback-link" @click="retryPlay">重新加载</button>
                <a v-if="video.url" :href="video.url" target="_blank" rel="noopener" class="fallback-link">打开原链接</a>
              </div>
            </div>
          </template>
          <iframe
            v-else-if="video.embedUrl"
            class="player"
            :src="video.embedUrl"
            frameborder="0"
            allowfullscreen
            allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
            referrerpolicy="no-referrer-when-downgrade"
          ></iframe>
          <div v-else class="player player-fallback" :style="gradientStyle(video.coverGradient, video.id)">
            <a v-if="video.url" :href="video.url" target="_blank" rel="noopener" class="fallback-link">▶ 前往原站观看</a>
            <span v-else>暂无可播放的视频源</span>
          </div>
        </div>

        <h1 class="video-title">{{ video.title }}</h1>

        <!-- 作者行 + 操作按钮 -->
        <div class="author-row">
          <div class="author-info" @click="goChannel">
            <UserAvatar :avatar="video.authorAvatar" :name="video.authorName" :size="44" />
            <div>
              <div class="author-name">{{ video.authorName || '校园创作者' }}</div>
              <div class="author-sub">{{ formatCount(video.viewCount) }} 次观看 · {{ formatTime(video.createdAt) }}</div>
            </div>
          </div>
          <div class="author-actions">
            <button
              v-if="!isOwnVideo"
              class="btn-primary small subscribe-btn"
              :class="{ subscribed }"
              :disabled="followLoading"
              @click="toggleSubscribe"
            >
              {{ subscribed ? '已订阅' : '订阅' }}
            </button>
            <div class="action-group">
              <button class="action-btn" :class="{ active: liked }" @click="toggleLike">
                {{ liked ? '❤️' : '🤍' }} {{ formatCount(likeCount) }}
              </button>
              <button class="action-btn" :class="{ active: favorited }" @click="toggleFavorite">
                {{ favorited ? '⭐' : '☆' }} {{ formatCount(favoriteCount) }}
              </button>
              <button class="action-btn" @click="handleShare">
                🔗 分享<span v-if="shareCount"> · {{ formatCount(shareCount) }}</span>
              </button>
              <button v-if="canDelete" class="action-btn danger" @click="handleDelete">
                🗑️ 删除
              </button>
            </div>
          </div>
        </div>

        <!-- 简介与标签 -->
        <div class="description-card">
          <p v-if="video.description" class="description">{{ video.description }}</p>
          <p v-else class="description muted">作者没有留下简介。</p>
          <div v-if="video.tags && video.tags.length" class="tag-row">
            <span v-for="tag in video.tags" :key="tag" class="tag-chip" @click="goTagSearch(tag)">#{{ tag }}</span>
          </div>
          <div class="stats-row">
            <span>▶ {{ formatCount(video.viewCount) }} 播放</span>
            <span>❤ {{ formatCount(likeCount) }} 点赞</span>
            <span>⭐ {{ formatCount(favoriteCount) }} 收藏</span>
            <span>💬 {{ video.commentCount != null ? formatCount(video.commentCount) : commentsLoading ? '—' : formatCount(comments.length) }} 评论</span>
            <span v-if="durationText">⏱ {{ durationText }}</span>
          </div>
        </div>

        <!-- 评论区 -->
        <section class="comments-section">
          <h2 class="comments-title">评论<template v-if="!commentsLoading">（{{ comments.length }}）</template></h2>
          <div v-if="currentUser" class="comment-form">
            <UserAvatar :avatar="currentUser.avatar" :name="currentUser.nickname || currentUser.username" :size="36" />
            <div class="comment-form-main">
              <textarea v-model="newComment" class="comment-input" rows="2" placeholder="发表友善的评论..."></textarea>
              <div class="comment-form-actions">
                <button class="btn-primary small" :disabled="commentSubmitting || !newComment.trim()" @click="submitComment()">
                  {{ commentSubmitting ? '发表中...' : '发表评论' }}
                </button>
              </div>
            </div>
          </div>
          <div v-else class="login-tip">
            <router-link to="/login">登录</router-link> 后参与评论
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
              @reply="handleReply"
            />
          </div>
          <p v-else class="empty-tip small">还没有评论，来抢沙发吧</p>
        </section>
      </div>

      <!-- 相关推荐 -->
      <aside class="detail-side">
        <h2 class="side-title">相关推荐</h2>
        <div v-if="relatedLoading" class="skeleton-list" aria-label="相关推荐加载中">
          <div v-for="n in 3" :key="n" class="skeleton-video">
            <div class="skeleton-cover"></div>
            <div class="skeleton-lines">
              <div class="skeleton-line"></div>
              <div class="skeleton-line short"></div>
            </div>
          </div>
        </div>
        <div v-else-if="related.length" class="related-list">
          <VideoCard v-for="item in related" :key="item.id" :video="item" />
        </div>
        <p v-else class="empty-tip small">暂无相关推荐</p>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
// ElMessage/ElMessageBox 由 unplugin-auto-import + ElementPlusResolver 按需注入（v2.6.0）
import UserAvatar from '../components/UserAvatar.vue'
import VideoCard from '../components/VideoCard.vue'
import CommentItem from '../components/CommentItem.vue'
import {
  getVideoById,
  getRelatedVideos,
  likeVideo,
  favoriteVideo,
  shareVideo,
  deleteVideo,
  getVideoComments,
  createVideoComment,
  followUser,
  unfollowUser
} from '../api/social'
import { getCurrentUser, formatCount, formatTime, formatDuration, gradientStyle, buildCommentTree, copyToClipboard, videoCover } from '../utils'

const route = useRoute()
const router = useRouter()
const currentUser = ref(getCurrentUser())
const video = ref(null)
const related = ref([])
const comments = ref([])
const loading = ref(true)
const liked = ref(false)
const favorited = ref(false)
const subscribed = ref(false)
const likeCount = ref(0)
const favoriteCount = ref(0)
const shareCount = ref(0)
const followLoading = ref(false)
const newComment = ref('')
const commentSubmitting = ref(false)
const playError = ref(false)
const playerKey = ref(0)
const commentsLoading = ref(true)
const relatedLoading = ref(true)
// 素材真实比例/时长（loadedmetadata 后填充，v2.5.0 自适应播放器）
const mediaRatio = ref(null)
const mediaDuration = ref(null)

const isShort = computed(() => video.value && (video.value.isShort === 1 || video.value.isShort === true))
const isOwnVideo = computed(() => currentUser.value && video.value && currentUser.value.id === video.value.authorId)
const canDelete = computed(() => isOwnVideo.value || currentUser.value?.role === 1)

const handleDelete = async () => {
  try {
    await ElMessageBox.confirm('确定删除这个视频吗？评论、点赞等关联数据会一并删除，不可恢复。',
      '删除视频', { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' })
  } catch { return }
  const res = await deleteVideo(video.value.id)
  if (res.success) {
    ElMessage.success('视频已删除')
    router.push('/videos')
  } else {
    ElMessage.error(res.message || '删除失败')
  }
}
const durationText = computed(
  () => formatDuration(video.value?.duration) || formatDuration(mediaDuration.value)
)
// 横屏素材即使标记 Shorts 也按横屏比例播放，不塞竖屏黑框
const isLandscape = computed(() => mediaRatio.value != null && mediaRatio.value > 1)
const playerStyle = computed(() =>
  mediaRatio.value ? { aspectRatio: String(mediaRatio.value) } : {}
)
// mp4/webm 直链（parseUrl 统一记为 mp4）经后端代理播放，解决源站国内无法直连
const isDirectVideo = computed(() => ['mp4', 'webm'].includes(video.value?.sourceType))
// 本站自托管视频（v3.0.0，url 为 /videos/*.mp4 相对路径）同源直连播放，
// 不经后端流代理；外站 mp4 直链仍走后端代理解决国内直连问题
const streamUrl = computed(() => {
  if (!video.value) return ''
  const url = String(video.value.url || '')
  return url.startsWith('/') ? url : `/api/video/stream/${video.value.id}`
})
const posterUrl = computed(() => videoCover(video.value))
const commentTree = computed(() => buildCommentTree(comments.value))

const loadVideo = async (id) => {
  loading.value = true
  video.value = null
  playError.value = false
  comments.value = []
  related.value = []
  commentsLoading.value = true
  relatedLoading.value = true
  mediaRatio.value = null
  mediaDuration.value = null
  try {
    const res = await getVideoById(id, currentUser.value?.id)
    if (res.success && res.data) {
      video.value = res.data
      liked.value = !!res.data.liked
      favorited.value = !!res.data.favorited
      subscribed.value = !!res.data.subscribed
      likeCount.value = res.data.likeCount || 0
      favoriteCount.value = res.data.favoriteCount || 0
      shareCount.value = res.data.shareCount || 0
    }
  } catch (err) {
    console.error('加载视频失败:', err)
  } finally {
    loading.value = false
  }
  loadRelated(id)
  loadComments(id)
}

const loadRelated = async (id) => {
  relatedLoading.value = true
  try {
    const res = await getRelatedVideos(id, 6)
    if (res.success) related.value = (res.data || []).filter((v) => String(v.id) !== String(id))
  } catch (err) {
    console.error('加载相关推荐失败:', err)
  } finally {
    relatedLoading.value = false
  }
}

const loadComments = async (id) => {
  commentsLoading.value = true
  try {
    const res = await getVideoComments(id)
    if (res.success) comments.value = res.data || []
  } catch (err) {
    console.error('加载评论失败:', err)
  } finally {
    commentsLoading.value = false
  }
}

const onLoadedMetadata = (event) => {
  const el = event.target
  if (el.videoWidth && el.videoHeight) {
    mediaRatio.value = el.videoWidth / el.videoHeight
  }
  if (Number.isFinite(el.duration) && el.duration > 0) {
    mediaDuration.value = el.duration
  }
}

const onPlayError = () => {
  playError.value = true
}

const retryPlay = () => {
  playError.value = false
  playerKey.value += 1
}

onMounted(() => loadVideo(route.params.id))
watch(() => route.params.id, (id) => {
  if (id && route.path.startsWith('/video/')) {
    currentUser.value = getCurrentUser()
    loadVideo(id)
  }
})

const requireLogin = (action) => {
  if (currentUser.value) return true
  ElMessage.warning(`请先登录后再${action}`)
  router.push('/login')
  return false
}

const toggleSubscribe = async () => {
  if (!requireLogin('订阅作者') || followLoading.value) return
  followLoading.value = true
  try {
    const res = subscribed.value
      ? await unfollowUser(video.value.authorId, currentUser.value.id)
      : await followUser(video.value.authorId, currentUser.value.id)
    if (res.success) {
      subscribed.value = !subscribed.value
      ElMessage.success(subscribed.value ? '订阅成功，新作品会出现在动态里' : '已取消订阅')
    } else {
      ElMessage.error(res.message || '操作失败，请稍后再试')
    }
  } catch {
    ElMessage.error('操作失败，请稍后再试')
  } finally {
    followLoading.value = false
  }
}

const toggleLike = async () => {
  if (!requireLogin('点赞')) return
  try {
    const res = await likeVideo(video.value.id, currentUser.value.id)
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
  if (!requireLogin('收藏')) return
  try {
    const res = await favoriteVideo(video.value.id, currentUser.value.id)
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

const handleShare = async () => {
  const link = window.location.href
  const copied = await copyToClipboard(link)
  try {
    const res = await shareVideo(video.value.id)
    if (res.success && res.data) shareCount.value = res.data.shareCount ?? shareCount.value
  } catch {
    // 分享计数失败不影响复制结果提示
  }
  ElMessage.success(copied ? '链接已复制，快分享给同学吧' : `分享链接：${link}`)
}

const submitComment = async (parentId = 0, content = null) => {
  const text = (content ?? newComment.value).trim()
  if (!text || !requireLogin('评论')) return false
  commentSubmitting.value = true
  try {
    const res = await createVideoComment(video.value.id, {
      userId: currentUser.value.id,
      content: text,
      parentId
    })
    if (res.success) {
      if (content == null) newComment.value = ''
      await loadComments(video.value.id)
      return true
    }
    ElMessage.error(res.message || '发表评论失败')
    return false
  } catch {
    ElMessage.error('发表评论失败，请稍后再试')
    return false
  } finally {
    commentSubmitting.value = false
  }
}

const handleReply = async ({ parentId, content, done }) => {
  await submitComment(parentId, content)
  if (done) done()
}

const goChannel = () => {
  if (video.value?.authorId) router.push(`/channel/${video.value.authorId}`)
}

const goTagSearch = (tag) => {
  router.push({ path: '/search', query: { keyword: tag, type: 'video' } })
}
</script>

<style scoped>
.detail-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 320px;
  gap: 28px;
  align-items: start;
}
.player-wrap {
  border-radius: var(--md-radius-xl);
  overflow: hidden;
  background: #000;
  aspect-ratio: 16 / 9;
  max-height: 78vh;
  margin: 0 auto;
  width: 100%;
  box-shadow: var(--md-shadow-2);
}
.player-wrap.short {
  aspect-ratio: 9 / 16;
  max-height: 72vh;
  width: min(420px, 100%);
}
.player-wrap video.player {
  object-fit: contain;
  background: #000;
}
.player {
  width: 100%;
  height: 100%;
  display: block;
  border: none;
}
.player-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 16px;
}
.play-error {
  flex-direction: column;
  gap: 16px;
  padding: 24px;
  text-align: center;
}
.play-error-text {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  text-shadow: 0 1px 4px rgba(0, 0, 0, 0.45);
}
.play-error-actions {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  justify-content: center;
}
button.fallback-link {
  border: none;
  cursor: pointer;
  font-size: 15px;
}
.fallback-link {
  color: #fff;
  font-weight: 700;
  text-decoration: none;
  background: rgba(0, 0, 0, 0.4);
  padding: 12px 26px;
  border-radius: 999px;
}
.video-title {
  font-size: 23px;
  line-height: 1.4;
  margin: 18px 0 14px;
  color: var(--md-on-surface);
}
.author-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}
.author-info {
  display: flex;
  align-items: center;
  gap: 12px;
  cursor: pointer;
  min-width: 0;
  min-height: var(--md-touch);
}
.author-name,
.author-sub {
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.author-name {
  font-weight: 700;
  font-size: 16px;
  color: var(--md-on-surface);
}
.author-sub {
  font-size: 13px;
  color: var(--md-on-surface-variant);
  margin-top: 2px;
}
.author-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.subscribe-btn.subscribed {
  background: var(--md-surface-container-highest);
  color: var(--md-on-surface);
}
.action-group {
  display: flex;
  background: var(--md-surface-container);
  border-radius: 999px;
  padding: 4px;
  gap: 2px;
}
.action-btn {
  border: none;
  background: transparent;
  color: var(--md-on-surface);
  font-size: 14px;
  font-weight: 600;
  min-height: 44px;
  padding: 8px 16px;
  border-radius: var(--md-radius-full);
  cursor: pointer;
  font-family: inherit;
  transition: background 0.2s;
  white-space: nowrap;
}
.action-btn:hover {
  background: var(--md-surface-container-highest);
}
.action-btn.active {
  background: var(--md-primary-container);
  color: var(--md-on-primary-container);
}
.description-card {
  background: var(--md-surface-container-low);
  border: 1px solid color-mix(in srgb, var(--md-outline-variant) 55%, transparent);
  border-radius: var(--md-radius-lg);
  padding: 18px 20px;
  margin-top: 18px;
}
.description {
  line-height: 1.75;
  font-size: 15px;
  color: var(--md-on-surface);
  white-space: pre-wrap;
  word-break: break-word;
}
.description.muted {
  color: var(--md-on-surface-variant);
}
.tag-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 14px;
}
.stats-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 20px;
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px dashed color-mix(in srgb, var(--md-outline-variant) 70%, transparent);
  font-size: 13px;
  color: var(--md-on-surface-variant);
  font-variant-numeric: tabular-nums;
}
.stats-row span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  white-space: nowrap;
}
.comments-section {
  margin-top: 30px;
}
.comments-title {
  font-size: 19px;
  margin-bottom: 16px;
  color: var(--md-on-surface);
}
.comment-form {
  display: flex;
  gap: 12px;
  margin-bottom: 10px;
}
.comment-form-main {
  flex: 1;
}
.comment-input {
  width: 100%;
  padding: 12px 16px;
  border: 1px solid var(--md-outline-variant);
  border-radius: var(--md-radius-md);
  background: var(--md-surface-container-lowest);
  color: var(--md-on-surface);
  font-size: 14px;
  resize: vertical;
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
  color: var(--md-on-surface-variant);
  margin-bottom: 10px;
}
.empty-tip.small {
  padding: 24px;
}
.side-title {
  font-size: 18px;
  margin-bottom: 16px;
  color: var(--md-on-surface);
}
.related-list {
  display: grid;
  gap: 16px;
}
@media (max-width: 960px) {
  .detail-layout {
    grid-template-columns: 1fr;
  }
  .related-list {
    grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  }
}

/* v3.0.0 */ .video-title { font-weight: 900; letter-spacing: -0.02em; }

</style>
