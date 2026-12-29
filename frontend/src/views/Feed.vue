<template>
  <div class="feed-page">
    <h1 class="page-title">📰 动态</h1>
    <p class="page-subtitle">
      {{ followedOnly ? '你关注的作者的最新文章与视频' : '发现校园里的新鲜内容' }}
    </p>

    <div v-if="!currentUser" class="guest-tip md-card">
      <span>👋 你正在浏览发现流，<router-link to="/login">登录</router-link> 后可以查看关注作者的动态。</span>
      <button class="btn-primary small" @click="router.push('/login')">去登录</button>
    </div>
    <div v-else-if="!followedOnly && !loading && items.length" class="guest-tip md-card">
      <span>你还没有关注任何作者，先看看发现流吧。去作者频道点「订阅」即可关注。</span>
      <button class="btn-tonal small" @click="router.push('/videos')">去发现创作者</button>
    </div>

    <div v-if="loading" class="skeleton-list" aria-label="动态加载中">
      <div v-for="n in 3" :key="n" class="skeleton-card">
        <div class="skeleton-cover"></div>
        <div class="skeleton-lines">
          <div class="skeleton-line title"></div>
          <div class="skeleton-line"></div>
          <div class="skeleton-line short"></div>
        </div>
      </div>
    </div>
    <div v-else-if="!items.length" class="empty-state">
      <div class="empty-state-icon">🌤️</div>
      <div class="empty-state-title">暂无动态</div>
      <p class="empty-state-text">关注的作者还没有新内容，先去首页或视频页逛逛，订阅几位创作者吧。</p>
      <div class="empty-state-actions">
        <router-link to="/" class="btn-primary">去首页看看</router-link>
        <router-link to="/videos" class="btn-tonal">看视频</router-link>
      </div>
    </div>
    <div v-else class="feed-list">
      <router-link
        v-for="item in items"
        :key="`${item.kind}-${item.id}`"
        :to="item.kind === 'video' ? `/video/${item.id}` : `/article/${item.id}`"
        class="feed-card"
      >
        <div
          v-if="item.kind === 'video'"
          class="feed-cover"
          :style="gradientStyle(item.coverGradient, item.id)"
        >
          <span class="play-icon">▶</span>
          <span class="kind-badge video">视频</span>
        </div>
        <img
          v-else-if="articleCover(item) && !failedCovers[item.id]"
          :src="resolveMediaUrl(articleCover(item))"
          :alt="item.title"
          class="feed-cover-img"
          loading="lazy"
          decoding="async"
          @error="failedCovers = { ...failedCovers, [item.id]: true }"
        />
        <div v-else class="feed-cover" :style="gradientStyle(item.coverGradient, item.id)">
          <span class="cover-letter">{{ (item.title || '文').charAt(0) }}</span>
          <span class="kind-badge">文章</span>
        </div>
        <div class="feed-info">
          <div class="feed-author" @click.stop.prevent="goChannel(item)">
            <UserAvatar :avatar="item.authorAvatar" :name="item.authorName" :size="28" />
            <span class="feed-author-name">{{ item.authorName || '校园创作者' }}</span>
            <span class="feed-time">{{ formatTime(item.createdAt) }}</span>
          </div>
          <h3 class="feed-title">{{ item.title }}</h3>
          <p v-if="item.summary || item.description" class="feed-summary">{{ item.summary || item.description }}</p>
          <div class="feed-meta">
            <span>{{ item.kind === 'video' ? '▶' : '👁' }} {{ formatCount(item.viewCount) }}</span>
            <span>❤ {{ formatCount(item.likeCount) }}</span>
            <span>💬 {{ formatCount(item.commentCount) }}</span>
          </div>
        </div>
      </router-link>
    </div>

    <div v-if="hasMore" class="load-more">
      <button class="btn-tonal" :disabled="loadingMore" @click="loadMore">
        {{ loadingMore ? '加载中...' : '加载更多' }}
      </button>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import UserAvatar from '../components/UserAvatar.vue'
import { getFeed } from '../api/social'
import { getCurrentUser, formatCount, formatTime, gradientStyle, resolveMediaUrl, articleCover } from '../utils'

const router = useRouter()
const currentUser = ref(getCurrentUser())
const items = ref([])
const followedOnly = ref(false)
const loading = ref(true)
const loadingMore = ref(false)
const currentPage = ref(1)
const pageSize = ref(10)
const total = ref(0)
const hasMore = ref(false)
const failedCovers = ref({})

const loadFeed = async (page = 1) => {
  if (page === 1) loading.value = true
  else loadingMore.value = true
  try {
    const params = { page, size: pageSize.value }
    if (currentUser.value) params.userId = currentUser.value.id
    const res = await getFeed(params)
    if (res.success) {
      const list = res.data || []
      items.value = page === 1 ? list : [...items.value, ...list]
      followedOnly.value = !!res.followedOnly
      total.value = res.total ?? items.value.length
      hasMore.value = items.value.length < total.value && list.length === pageSize.value
      currentPage.value = page
    }
  } catch (err) {
    console.error('加载动态失败:', err)
  } finally {
    loading.value = false
    loadingMore.value = false
  }
}

const loadMore = () => loadFeed(currentPage.value + 1)

const goChannel = (item) => {
  if (item.authorId) router.push(`/channel/${item.authorId}`)
}

onMounted(() => loadFeed(1))
</script>

<style scoped>
.feed-page {
  max-width: 860px;
  margin: 0 auto;
}
.guest-tip {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  padding: 18px 22px;
  margin-bottom: 24px;
  font-size: 14px;
  color: var(--md-on-surface-variant);
  background: var(--md-primary-container);
  color: var(--md-on-primary-container);
}
.feed-list {
  display: grid;
  gap: 18px;
}
.feed-card {
  display: flex;
  gap: 18px;
  background: var(--md-surface-container-low);
  border-radius: var(--md-radius-xl);
  padding: 16px;
  cursor: pointer;
  transition: transform 0.2s, box-shadow 0.2s;
  text-decoration: none;
  color: inherit;
  -webkit-tap-highlight-color: transparent;
  touch-action: manipulation;
}
.feed-cover,
.feed-cover-img {
  pointer-events: none;
}
.feed-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.1);
}
.feed-cover,
.feed-cover-img {
  width: 210px;
  height: 132px;
  border-radius: var(--md-radius-lg);
  flex: none;
  object-fit: cover;
  object-position: left center;
}
.feed-cover {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
}
.play-icon {
  width: 46px;
  height: 46px;
  border-radius: 50%;
  background: rgba(0, 0, 0, 0.45);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 17px;
  padding-left: 3px;
}
.cover-letter {
  font-size: 40px;
  font-weight: 700;
  color: rgba(255, 255, 255, 0.85);
}
.kind-badge {
  position: absolute;
  top: 10px;
  left: 10px;
  background: rgba(0, 0, 0, 0.55);
  color: #fff;
  font-size: 11px;
  font-weight: 700;
  padding: 3px 9px;
  border-radius: 999px;
}
.kind-badge.video {
  background: var(--v3-accent);
}
.feed-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.feed-author {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  margin-bottom: 8px;
}
.feed-author-name {
  font-weight: 600;
  color: var(--md-on-surface);
}
.feed-author:hover .feed-author-name {
  color: var(--md-primary);
}
.feed-time {
  color: var(--md-on-surface-variant);
}
.feed-title {
  font-size: 18px;
  line-height: 1.45;
  color: var(--md-on-surface);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.feed-summary {
  color: var(--md-on-surface-variant);
  font-size: 14px;
  line-height: 1.6;
  margin-top: 6px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.feed-meta {
  margin-top: auto;
  padding-top: 10px;
  display: flex;
  gap: 16px;
  font-size: 13px;
  color: var(--md-on-surface-variant);
}
.load-more {
  text-align: center;
  margin-top: 28px;
}
@media (max-width: 640px) {
  .feed-card {
    flex-direction: column;
    gap: 12px;
  }
  .feed-cover,
  .feed-cover-img {
    width: 100%;
    height: 170px;
  }
}

/* v3.0.0 */ .feed-card { border: 1px solid var(--v3-line); border-radius: 24px; background: var(--v3-card); }

</style>
