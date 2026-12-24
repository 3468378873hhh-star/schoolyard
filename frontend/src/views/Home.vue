<template>
  <div class="home-page">
    <!-- Hero -->
    <section class="hero">
      <h1 class="hero-title">记录校园，分享青春</h1>
      <p class="hero-subtitle">文章 · 视频 · 动态，和同学一起留下校园里的每个瞬间</p>
      <SearchBox v-model="searchKeyword" class="hero-search" @search="handleSearch" />
      <div class="hero-actions">
        <button class="btn-primary" @click="router.push('/videos')">▶ 看视频</button>
        <button class="btn-tonal" @click="goWrite">✍️ 写文章</button>
        <button class="btn-tonal" @click="router.push('/feed')">📰 看动态</button>
      </div>
    </section>

    <!-- 为你推荐 -->
    <section v-if="recommendations.length" class="recommend-section">
      <h2 class="section-heading">✨ 为你推荐</h2>
      <div class="recommend-grid">
        <ArticleCard
          v-for="article in recommendations"
          :key="article.id"
          :article="article"
          :category-name="getCategoryName(article.categoryId)"
        />
      </div>
    </section>

    <!-- Shorts 横滑条 -->
    <section v-if="shorts.length" class="shorts-section">
      <div class="section-head-row">
        <h2 class="section-heading"><span class="shorts-logo">⚡</span> Shorts 短视频</h2>
        <router-link to="/videos" class="more-link">查看全部 →</router-link>
      </div>
      <div class="shorts-row">
        <VideoCard v-for="video in shorts" :key="video.id" :video="video" short class="short-card" />
      </div>
    </section>

    <!-- 最新文章 + 侧栏 -->
    <div class="content-wrapper">
      <div class="articles-section">
        <h2 class="section-heading">📝 最新文章</h2>
        <div v-if="loading" class="empty-tip">加载中...</div>
        <div v-else-if="!articles.length" class="empty-tip">暂无文章，来写第一篇吧</div>
        <div v-else class="articles-list">
          <ArticleCard
            v-for="article in articles"
            :key="article.id"
            :article="article"
            :category-name="getCategoryName(article.categoryId)"
          />
        </div>
        <el-pagination
          v-if="total > pageSize"
          class="home-pagination"
          background
          layout="prev, pager, next, total"
          :total="total"
          :page-size="pageSize"
          :current-page="currentPage"
          @current-change="handlePageChange"
        />
      </div>

      <aside class="sidebar">
        <div class="sidebar-section">
          <h3>🔥 热门排行</h3>
          <ol class="hot-list">
            <li v-for="(hot, index) in hotArticles" :key="hot.id" @click="goToArticle(hot.id)">
              <span class="hot-rank" :class="{ top: index < 3 }">{{ index + 1 }}</span>
              <span class="hot-title">{{ hot.title }}</span>
              <span class="hot-views">👁 {{ formatCount(hot.viewCount) }}</span>
            </li>
          </ol>
          <p v-if="!hotArticles.length" class="hot-empty">暂无热门文章</p>
        </div>

        <div v-if="tagCloud.length" class="sidebar-section">
          <h3>🏷️ 标签云</h3>
          <div class="tag-cloud">
            <button
              v-for="tag in tagCloud"
              :key="tag.id"
              class="cloud-tag"
              :style="tagStyle(tag)"
              @click="goTagSearch(tag)"
            >
              {{ tag.name }}<span v-if="tag.count" class="cloud-count">{{ tag.count }}</span>
            </button>
          </div>
        </div>

        <div class="sidebar-section">
          <h3>📂 文章分类</h3>
          <ul class="category-list">
            <li v-for="category in categories" :key="category.id">
              <router-link :to="`/category/${category.id}`">{{ category.name }}</router-link>
            </li>
          </ul>
          <p v-if="!categories.length" class="hot-empty">暂无分类</p>
        </div>

        <div class="sidebar-section">
          <h3>📊 统计信息</h3>
          <div class="stats">
            <div class="stat-item">
              <span class="stat-value">{{ total }}</span>
              <span class="stat-label">文章数</span>
            </div>
            <div class="stat-item">
              <span class="stat-value">{{ categories.length }}</span>
              <span class="stat-label">分类数</span>
            </div>
          </div>
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import SearchBox from '../components/SearchBox.vue'
import ArticleCard from '../components/ArticleCard.vue'
import VideoCard from '../components/VideoCard.vue'
import { getArticles, getHotArticles } from '../api/article'
import { getCategories } from '../api/category'
import { getRecommendations, getTagCloud, getVideoList } from '../api/social'
import { getCurrentUser, formatCount } from '../utils'

const router = useRouter()
const articles = ref([])
const categories = ref([])
const hotArticles = ref([])
const recommendations = ref([])
const shorts = ref([])
const tagCloud = ref([])
const searchKeyword = ref('')
const currentPage = ref(1)
const pageSize = ref(5)
const total = ref(0)
const loading = ref(false)

onMounted(() => {
  loadArticles()
  loadCategories()
  loadHotArticles()
  loadRecommendations()
  loadShorts()
  loadTagCloud()
})

const loadArticles = async () => {
  loading.value = true
  try {
    const res = await getArticles({ page: currentPage.value, size: pageSize.value })
    if (res.success) {
      articles.value = res.data || []
      total.value = res.total ?? articles.value.length
    }
  } catch (err) {
    console.error('加载文章失败:', err)
  } finally {
    loading.value = false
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

const loadHotArticles = async () => {
  try {
    const res = await getHotArticles(5)
    if (res.success) hotArticles.value = res.data || []
  } catch (err) {
    console.error('加载热门文章失败:', err)
  }
}

// 为你推荐：登录按兴趣推荐，游客/冷启动时后端回退热门；接口异常时用热门兜底
const loadRecommendations = async () => {
  try {
    const user = getCurrentUser()
    const params = { limit: 4 }
    if (user) params.userId = user.id
    const res = await getRecommendations(params)
    if (res.success && Array.isArray(res.data) && res.data.length) {
      recommendations.value = res.data.slice(0, 4)
      return
    }
    throw new Error('recommend empty')
  } catch {
    try {
      const res = await getHotArticles(4)
      if (res.success) recommendations.value = res.data || []
    } catch (err) {
      console.error('加载推荐失败:', err)
    }
  }
}

const loadShorts = async () => {
  try {
    const res = await getVideoList({ shortOnly: true, sort: 'hot', page: 1, size: 12 })
    if (res.success) shorts.value = res.data || []
  } catch (err) {
    console.error('加载短视频失败:', err)
  }
}

const loadTagCloud = async () => {
  try {
    const res = await getTagCloud()
    if (res.success) tagCloud.value = res.data || []
  } catch (err) {
    console.error('加载标签云失败:', err)
  }
}

const handleSearch = (value) => {
  router.push({ path: '/search', query: value ? { keyword: value } : {} })
}

const handlePageChange = (page) => {
  currentPage.value = page
  loadArticles()
}

const getCategoryName = (categoryId) => categories.value.find((c) => c.id === categoryId)?.name || ''

const goToArticle = (id) => router.push(`/article/${id}`)

const goTagSearch = (tag) => {
  router.push({ path: '/search', query: { tagId: tag.id } })
}

const goWrite = () => {
  if (!getCurrentUser()) {
    ElMessage.warning('请先登录后再写文章')
    router.push('/login')
    return
  }
  router.push('/write')
}

// 标签云字号随热度变化，颜色优先用后端返回的 color
const tagStyle = (tag) => {
  const max = Math.max(...tagCloud.value.map((t) => t.count || 1), 1)
  const ratio = (tag.count || 1) / max
  const style = { fontSize: `${13 + Math.round(ratio * 6)}px` }
  if (tag.color) {
    style.background = tag.color
    style.color = '#fff'
  }
  return style
}
</script>

<style scoped>
.hero {
  text-align: center;
  padding: 52px 24px 44px;
  border-radius: var(--md-radius-xl);
  background: linear-gradient(135deg, var(--md-primary-container) 0%, var(--md-tertiary-container) 100%);
  margin-bottom: 12px;
}
.hero-title {
  font-size: 40px;
  font-weight: 800;
  letter-spacing: 2px;
  color: var(--md-on-primary-container);
}
.hero-subtitle {
  margin-top: 12px;
  font-size: 15px;
  color: var(--md-on-primary-container);
  opacity: 0.82;
}
.hero-search {
  max-width: 620px;
  margin: 28px auto 0;
  text-align: left;
}
.hero-actions {
  display: flex;
  justify-content: center;
  gap: 12px;
  margin-top: 22px;
  flex-wrap: wrap;
}
.recommend-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(420px, 1fr));
  gap: 18px;
}
.section-head-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.section-head-row .section-heading {
  margin-bottom: 16px;
}
.more-link {
  font-size: 14px;
  font-weight: 600;
  text-decoration: none;
  white-space: nowrap;
}
.shorts-logo {
  color: #e62117;
}
.shorts-row {
  display: flex;
  gap: 14px;
  overflow-x: auto;
  padding: 4px 2px 14px;
  scroll-snap-type: x mandatory;
}
.short-card {
  flex: none;
  width: 168px;
  scroll-snap-align: start;
}
.content-wrapper {
  display: flex;
  gap: 28px;
  align-items: flex-start;
}
.articles-section {
  flex: 1;
  min-width: 0;
}
.articles-list {
  display: grid;
  gap: 18px;
}
.home-pagination {
  margin-top: 26px;
  justify-content: center;
}
.sidebar {
  width: 300px;
  flex: none;
  margin-top: 28px;
}
.sidebar-section {
  background: var(--md-surface-container-low);
  padding: 22px;
  border-radius: var(--md-radius-xl);
  margin-bottom: 20px;
}
.sidebar-section h3 {
  font-size: 16px;
  color: var(--md-on-surface);
  margin-bottom: 14px;
}
.hot-list {
  list-style: none;
}
.hot-list li {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 9px 0;
  border-bottom: 1px dashed var(--md-outline-variant);
  cursor: pointer;
  font-size: 14px;
}
.hot-list li:last-child {
  border-bottom: none;
}
.hot-rank {
  flex: none;
  width: 21px;
  height: 21px;
  line-height: 21px;
  text-align: center;
  border-radius: 7px;
  background: var(--md-surface-container-highest);
  color: var(--md-on-surface-variant);
  font-size: 12px;
  font-weight: 700;
}
.hot-rank.top {
  background: var(--md-primary);
  color: var(--md-on-primary);
}
.hot-title {
  flex: 1;
  color: var(--md-on-surface);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.hot-list li:hover .hot-title {
  color: var(--md-primary);
}
.hot-views {
  flex: none;
  color: var(--md-on-surface-variant);
  font-size: 12px;
}
.hot-empty {
  color: var(--md-on-surface-variant);
  font-size: 13px;
}
.tag-cloud {
  display: flex;
  flex-wrap: wrap;
  gap: 9px;
}
.cloud-tag {
  border: none;
  background: var(--md-secondary-container);
  color: var(--md-on-secondary-container);
  padding: 6px 14px;
  border-radius: 999px;
  cursor: pointer;
  font-family: inherit;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  transition: transform 0.15s, opacity 0.15s;
}
.cloud-tag:hover {
  transform: translateY(-1px);
  opacity: 0.88;
}
.cloud-count {
  font-size: 11px;
  opacity: 0.75;
}
.category-list {
  list-style: none;
}
.category-list li {
  margin-bottom: 4px;
}
.category-list li a {
  display: block;
  padding: 8px 12px;
  border-radius: var(--md-radius-md);
  color: var(--md-on-surface);
  text-decoration: none;
  font-size: 14px;
  transition: background 0.2s;
}
.category-list li a:hover {
  background: var(--md-surface-container-high);
  color: var(--md-primary);
}
.stats {
  display: flex;
  justify-content: space-around;
}
.stat-item {
  text-align: center;
}
.stat-value {
  display: block;
  font-size: 25px;
  font-weight: 800;
  color: var(--md-primary);
}
.stat-label {
  font-size: 12px;
  color: var(--md-on-surface-variant);
}
@media (max-width: 960px) {
  .content-wrapper {
    flex-direction: column;
  }
  .sidebar {
    width: 100%;
    margin-top: 8px;
  }
  .recommend-grid {
    grid-template-columns: 1fr;
  }
}
@media (max-width: 640px) {
  .hero {
    padding: 36px 18px 30px;
  }
  .hero-title {
    font-size: 29px;
  }
  .short-card {
    width: 132px;
  }
}
</style>
