<template>
  <div class="favorites-page">
    <h1 class="page-title">⭐ 我的收藏</h1>
    <p class="page-subtitle">收藏过的文章与视频都在这里</p>

    <div class="channel-tabs">
      <button class="tab-btn" :class="{ active: activeTab === 'articles' }" @click="activeTab = 'articles'">
        文章收藏（{{ articles.length }}）
      </button>
      <button class="tab-btn" :class="{ active: activeTab === 'videos' }" @click="activeTab = 'videos'">
        视频收藏（{{ videos.length }}）
      </button>
    </div>

    <div v-if="loading" class="skeleton-list" aria-label="加载中">
      <div v-for="n in 3" :key="n" class="skeleton-card">
        <div class="skeleton-lines">
          <div class="skeleton-line title"></div>
          <div class="skeleton-line"></div>
        </div>
      </div>
    </div>
    <template v-else-if="activeTab === 'articles'">
      <div v-if="articles.length" class="article-list">
        <ArticleCard
          v-for="article in articles"
          :key="article.id"
          :article="article"
          :category-name="getCategoryName(article.categoryId)"
        />
      </div>
      <div v-else class="empty-state">
        <div class="empty-state-icon">⭐</div>
        <div class="empty-state-title">还没有收藏的文章</div>
        <p class="empty-state-text">在文章页点「收藏」，喜欢的文章就会出现在这里。</p>
        <div class="empty-state-actions">
          <router-link to="/" class="btn-primary">去首页逛逛</router-link>
        </div>
      </div>
    </template>
    <template v-else>
      <div v-if="videos.length" class="video-grid">
        <VideoCard v-for="video in videos" :key="video.id" :video="video" />
      </div>
      <div v-else class="empty-state">
        <div class="empty-state-icon">🎬</div>
        <div class="empty-state-title">还没有收藏的视频</div>
        <p class="empty-state-text">在视频页点「收藏」，喜欢的视频就会出现在这里。</p>
        <div class="empty-state-actions">
          <router-link to="/videos" class="btn-primary">去视频页逛逛</router-link>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
// ElMessage/ElMessageBox 由 unplugin-auto-import + ElementPlusResolver 按需注入（v2.6.0）
import ArticleCard from '../components/ArticleCard.vue'
import VideoCard from '../components/VideoCard.vue'
import { getFavoriteArticles, getFavoriteVideos } from '../api/social'
import { getCategories } from '../api/category'
import { getCurrentUser } from '../utils'

const router = useRouter()
const currentUser = ref(getCurrentUser())
const activeTab = ref('articles')
const articles = ref([])
const videos = ref([])
const categories = ref([])
const loading = ref(true)

const getCategoryName = (categoryId) => categories.value.find((c) => c.id === categoryId)?.name || ''

onMounted(async () => {
  if (!currentUser.value) {
    ElMessage.warning('请先登录后查看我的收藏')
    router.push('/login')
    return
  }
  try {
    const [articleRes, videoRes, categoryRes] = await Promise.allSettled([
      getFavoriteArticles(currentUser.value.id),
      getFavoriteVideos(currentUser.value.id),
      getCategories()
    ])
    if (articleRes.status === 'fulfilled' && articleRes.value.success) {
      articles.value = articleRes.value.data || []
    }
    if (videoRes.status === 'fulfilled' && videoRes.value.success) {
      videos.value = videoRes.value.data || []
    }
    if (categoryRes.status === 'fulfilled' && categoryRes.value.success) {
      categories.value = categoryRes.value.data || []
    }
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.channel-tabs {
  display: flex;
  gap: 8px;
  margin-bottom: 24px;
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
.article-list {
  display: grid;
  gap: 18px;
  max-width: 900px;
}
.video-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 22px;
}
@media (max-width: 640px) {
  .video-grid {
    grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
    gap: 14px;
  }
}

/* v3.0.0 胶囊 Tab */
.channel-tabs { border-bottom: none; gap: 8px; }
.tab-btn { border: 1px solid var(--v3-line); border-radius: 999px; background: var(--v3-card); padding: 10px 24px; margin-bottom: 0; min-height: 44px; }
.tab-btn.active { background: var(--v3-ink); color: var(--v3-bg); border-color: var(--v3-ink); font-weight: 800; }
html.dark .tab-btn.active { background: var(--v3-accent); color: #111110; border-color: var(--v3-accent); }

</style>
