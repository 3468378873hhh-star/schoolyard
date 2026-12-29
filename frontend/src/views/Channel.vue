<template>
  <div class="channel-page">
    <div v-if="loading" class="skeleton-list" aria-label="频道加载中">
      <div class="skeleton-card">
        <div class="skeleton-lines">
          <div class="skeleton-line title"></div>
          <div class="skeleton-line short"></div>
          <div class="skeleton-line"></div>
        </div>
      </div>
    </div>
    <template v-else>
      <!-- 频道横幅 -->
      <div class="channel-banner" :style="gradientStyle(null, channelId)"></div>
      <div class="channel-head">
        <UserAvatar :avatar="channelUser.avatar" :name="displayName" :size="96" class="channel-avatar" />
        <div class="channel-info">
          <h1 class="channel-name">{{ displayName }}</h1>
          <p v-if="channelUser.username" class="channel-username">@{{ channelUser.username }}</p>
          <p v-if="channelUser.bio || channelUser.introduction" class="channel-bio">
            {{ channelUser.bio || channelUser.introduction }}
          </p>
          <div class="channel-stats">
            <span><strong>{{ formatCount(followers) }}</strong> 订阅者</span>
            <span><strong>{{ formatCount(followings) }}</strong> 关注</span>
            <span><strong>{{ formatCount(articleCount) }}</strong> 文章</span>
            <span><strong>{{ formatCount(videoCount) }}</strong> 视频</span>
          </div>
        </div>
        <div class="channel-actions">
          <template v-if="isOwnChannel">
            <button class="btn-tonal" @click="router.push('/write')">✍️ 写文章</button>
            <button class="btn-primary" @click="router.push('/publish-video')">🎬 发布视频</button>
          </template>
          <button
            v-else
            class="btn-primary subscribe-btn"
            :class="{ subscribed }"
            :disabled="followLoading"
            @click="toggleSubscribe"
          >
            {{ subscribed ? '已订阅' : '订阅' }}
          </button>
        </div>
      </div>

      <!-- Tabs -->
      <div class="channel-tabs">
        <button class="tab-btn" :class="{ active: activeTab === 'videos' }" @click="activeTab = 'videos'">
          视频（{{ videos.length }}）
        </button>
        <button class="tab-btn" :class="{ active: activeTab === 'articles' }" @click="activeTab = 'articles'">
          文章（{{ articles.length }}）
        </button>
      </div>

      <section v-if="activeTab === 'videos'">
        <div v-if="videos.length" class="video-grid">
          <VideoCard v-for="video in videos" :key="video.id" :video="video" />
        </div>
        <div v-else class="empty-state">
          <div class="empty-state-icon">📺</div>
          <div class="empty-state-title">该频道还没有发布视频</div>
          <p class="empty-state-text">{{ isOwnChannel ? '发布你的第一个视频，让大家认识你吧。' : '先去看看其他创作者的视频吧。' }}</p>
          <div class="empty-state-actions">
            <router-link v-if="isOwnChannel" to="/publish-video" class="btn-primary">🎬 发布视频</router-link>
            <router-link v-else to="/videos" class="btn-primary">去看其他视频</router-link>
          </div>
        </div>
      </section>
      <section v-else>
        <div v-if="articles.length" class="article-list">
          <ArticleCard
            v-for="article in articles"
            :key="article.id"
            :article="article"
            :category-name="getCategoryName(article.categoryId)"
          />
        </div>
        <div v-else class="empty-state">
          <div class="empty-state-icon">📝</div>
          <div class="empty-state-title">该频道还没有发布文章</div>
          <p class="empty-state-text">{{ isOwnChannel ? '写下你的第一篇文章，分享校园生活吧。' : '先去首页看看其他文章吧。' }}</p>
          <div class="empty-state-actions">
            <router-link v-if="isOwnChannel" to="/write" class="btn-primary">✍️ 写文章</router-link>
            <router-link v-else to="/" class="btn-primary">去首页看看</router-link>
          </div>
        </div>
      </section>
    </template>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
// ElMessage/ElMessageBox 由 unplugin-auto-import + ElementPlusResolver 按需注入（v2.6.0）
import UserAvatar from '../components/UserAvatar.vue'
import VideoCard from '../components/VideoCard.vue'
import ArticleCard from '../components/ArticleCard.vue'
import { getChannel, getAuthorVideos, followUser, unfollowUser } from '../api/social'
import { getArticles } from '../api/article'
import { getCategories } from '../api/category'
import { getCurrentUser, formatCount, gradientStyle } from '../utils'

const route = useRoute()
const router = useRouter()
const currentUser = ref(getCurrentUser())
const loading = ref(true)
const channel = ref(null)
const videos = ref([])
const articles = ref([])
const categories = ref([])
const activeTab = ref('videos')
const subscribed = ref(false)
const followLoading = ref(false)

const channelId = computed(() => route.params.id)
const channelUser = computed(() => channel.value?.user || {})
const displayName = computed(() => channelUser.value.nickname || channelUser.value.username || '校园创作者')
const followers = computed(() => channel.value?.followers ?? 0)
const followings = computed(() => channel.value?.followings ?? 0)
const articleCount = computed(() => channel.value?.articleCount ?? articles.value.length)
const videoCount = computed(() => channel.value?.videoCount ?? videos.value.length)
const isOwnChannel = computed(() => currentUser.value && String(currentUser.value.id) === String(channelId.value))

const loadChannel = async (id) => {
  loading.value = true
  videos.value = []
  articles.value = []
  try {
    const res = await getChannel(id, currentUser.value?.id)
    if (res.success && res.data) {
      channel.value = res.data
      subscribed.value = !!res.data.subscribed
    } else {
      channel.value = { user: {} }
    }
  } catch (err) {
    console.error('加载频道失败:', err)
    channel.value = { user: {} }
  }
  await Promise.allSettled([loadVideos(id), loadArticles(id)])
  // 默认打开有内容的页签（v2.5.0）：无视频有文章时默认文章页签
  activeTab.value = videos.value.length || !articles.value.length ? 'videos' : 'articles'
  loading.value = false
}

const loadVideos = async (id) => {
  try {
    const res = await getAuthorVideos(id)
    if (res.success) videos.value = res.data || []
  } catch (err) {
    console.error('加载频道视频失败:', err)
  }
}

// 文章接口不支持按 authorId 查询时，取较大一页后在前端按 authorId 过滤
const loadArticles = async (id) => {
  try {
    const res = await getArticles({ page: 1, size: 100, authorId: id })
    if (res.success) {
      const list = res.data || []
      const filtered = list.filter((a) => String(a.authorId) === String(id))
      // 若后端已按 authorId 过滤，filtered 即全部；若返回的是全站文章，则用过滤结果
      articles.value = filtered.length || list.length === 0 ? filtered : []
    }
  } catch (err) {
    console.error('加载频道文章失败:', err)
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

const getCategoryName = (categoryId) => categories.value.find((c) => c.id === categoryId)?.name || ''

const toggleSubscribe = async () => {
  if (!currentUser.value) {
    ElMessage.warning('请先登录后再订阅')
    router.push('/login')
    return
  }
  if (followLoading.value) return
  followLoading.value = true
  try {
    const res = subscribed.value
      ? await unfollowUser(channelId.value, currentUser.value.id)
      : await followUser(channelId.value, currentUser.value.id)
    if (res.success) {
      subscribed.value = !subscribed.value
      if (channel.value) {
        channel.value.followers = Math.max(0, (channel.value.followers || 0) + (subscribed.value ? 1 : -1))
      }
      ElMessage.success(subscribed.value ? '订阅成功' : '已取消订阅')
    } else {
      ElMessage.error(res.message || '操作失败，请稍后再试')
    }
  } catch {
    ElMessage.error('操作失败，请稍后再试')
  } finally {
    followLoading.value = false
  }
}

onMounted(() => {
  loadChannel(channelId.value)
  loadCategories()
})
watch(() => route.params.id, (id) => {
  if (id && route.path.startsWith('/channel/')) {
    currentUser.value = getCurrentUser()
    loadChannel(id)
  }
})
</script>

<style scoped>
.channel-banner {
  height: 170px;
  border-radius: var(--md-radius-xl);
}
.channel-head {
  display: flex;
  align-items: flex-end;
  gap: 22px;
  padding: 0 28px;
  margin-top: -48px;
  flex-wrap: wrap;
  position: relative;
  z-index: 1;
}
.channel-avatar {
  border: 5px solid var(--md-surface);
  box-shadow: 0 6px 20px rgba(0, 0, 0, 0.15);
}
.channel-info {
  flex: 1;
  min-width: 220px;
  /* 名称区下移避开横幅重叠（v2.5.0）：头像压横幅，文字在横幅下方 */
  padding-top: 52px;
  padding-bottom: 4px;
}
.channel-name {
  font-size: 27px;
  font-weight: 800;
  line-height: 1.3;
  color: var(--md-on-surface);
  word-break: break-word;
}
.channel-username {
  color: var(--md-on-surface-variant);
  font-size: 14px;
  margin-top: 2px;
}
.channel-bio {
  color: var(--md-on-surface-variant);
  font-size: 14px;
  line-height: 1.6;
  margin-top: 8px;
}
.channel-stats {
  display: flex;
  flex-wrap: wrap;
  gap: 20px;
  margin-top: 10px;
  font-size: 14px;
  color: var(--md-on-surface-variant);
}
.channel-stats strong {
  color: var(--md-on-surface);
  font-size: 16px;
}
.channel-actions {
  display: flex;
  gap: 10px;
  padding-bottom: 6px;
  flex-wrap: wrap;
}
.subscribe-btn.subscribed {
  background: var(--md-surface-container-highest);
  color: var(--md-on-surface);
}
.channel-tabs {
  display: flex;
  gap: 8px;
  margin: 30px 0 22px;
  border-bottom: 1px solid var(--md-outline-variant);
}
.tab-btn {
  border: none;
  background: transparent;
  font-size: 16px;
  font-weight: 600;
  color: var(--md-on-surface-variant);
  padding: 12px 22px;
  cursor: pointer;
  border-bottom: 3px solid transparent;
  margin-bottom: -1px;
  font-family: inherit;
  transition: all 0.2s;
}
.tab-btn:hover {
  color: var(--md-on-surface);
}
.tab-btn.active {
  color: var(--md-primary);
  border-bottom-color: var(--md-primary);
}
.video-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 22px;
}
.article-list {
  display: grid;
  gap: 18px;
}
@media (max-width: 640px) {
  .channel-banner {
    height: 120px;
  }
  .channel-head {
    padding: 0 6px;
    gap: 14px;
  }
  .channel-info {
    min-width: 0;
    flex-basis: calc(100% - 120px);
  }
  .video-grid {
    grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
    gap: 14px;
  }
}

/* v3.0.0 */ .channel-banner { border-radius: 28px; } .channel-name { font-weight: 900; letter-spacing: -0.02em; }

</style>
