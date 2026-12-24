<template>
  <div class="home-page">
    <!-- Hero -->
    <section class="hero">
      <img class="hero-bg" src="/covers/banner-campus.svg" alt="" aria-hidden="true" />
      <div class="hero-inner">
        <span class="hero-eyebrow">🎓 校园社区 · 文章 / 视频 / 动态</span>
        <h1 class="hero-title">记录校园，<br class="hero-br" />分享青春</h1>
        <p class="hero-subtitle">和同学一起留下校园里的每个瞬间——课堂、社团、晚霞与成长。</p>
        <SearchBox v-model="searchKeyword" class="hero-search" @search="handleSearch" />
        <div class="hero-actions">
          <button class="btn-primary" @click="router.push('/videos')">▶ 看视频</button>
          <button class="btn-tonal" @click="goWrite">✍️ 写文章</button>
          <button class="btn-tonal" @click="router.push('/feed')">📰 看动态</button>
        </div>
        <!-- 数据条：均为接口真实返回（文章总数/分类数/标签数），未加载时显示占位符 -->
        <dl class="hero-stats">
          <div class="hero-stat">
            <dt>篇文章</dt>
            <dd>{{ articlesLoaded ? total : '—' }}</dd>
          </div>
          <div class="hero-stat">
            <dt>个分类</dt>
            <dd>{{ categoriesLoaded ? categories.length : '—' }}</dd>
          </div>
          <div class="hero-stat">
            <dt>个标签</dt>
            <dd>{{ tagsLoaded ? tagCloud.length : '—' }}</dd>
          </div>
        </dl>
      </div>
    </section>

    <!-- 为你推荐 -->
    <section v-if="recommendLoading || recommendations.length" class="recommend-section">
      <h2 class="section-heading">✨ 为你推荐</h2>
      <div v-if="recommendLoading" class="skeleton-list" aria-label="推荐加载中">
        <div v-for="n in 2" :key="n" class="skeleton-card">
          <div class="skeleton-cover"></div>
          <div class="skeleton-lines">
            <div class="skeleton-line title"></div>
            <div class="skeleton-line short"></div>
          </div>
        </div>
      </div>
      <div v-else class="recommend-grid">
        <ArticleCard
          v-for="article in recommendations"
          :key="article.id"
          :article="article"
          :category-name="getCategoryName(article.categoryId)"
        />
      </div>
    </section>

    <!-- Shorts 横滑条 -->
    <section v-if="shortsLoading || shorts.length" class="shorts-section">
      <div class="section-head-row">
        <h2 class="section-heading"><span class="shorts-logo">⚡</span> Shorts 短视频</h2>
        <router-link to="/videos" class="more-link">查看全部 →</router-link>
      </div>
      <div v-if="shortsLoading" class="shorts-row" aria-label="短视频加载中">
        <div v-for="n in 5" :key="n" class="skeleton-video short-card">
          <div class="skeleton-cover short-skeleton-cover"></div>
          <div class="skeleton-lines">
            <div class="skeleton-line"></div>
          </div>
        </div>
      </div>
      <div v-else class="shorts-row">
        <VideoCard v-for="video in shorts" :key="video.id" :video="video" short class="short-card" />
      </div>
    </section>

    <!-- 最新文章 + 侧栏 -->
    <div class="content-wrapper">
      <div class="articles-section">
        <h2 class="section-heading">📝 最新文章</h2>
        <div v-if="loading" class="skeleton-list" aria-label="文章加载中">
          <div v-for="n in 3" :key="n" class="skeleton-card">
            <div class="skeleton-cover"></div>
            <div class="skeleton-lines">
              <div class="skeleton-line title"></div>
              <div class="skeleton-line"></div>
              <div class="skeleton-line short"></div>
            </div>
          </div>
        </div>
        <div v-else-if="!articles.length" class="empty-state">
          <div class="empty-state-icon">📝</div>
          <div class="empty-state-title">暂无文章</div>
          <p class="empty-state-text">这里还空着，来写下校园里的第一篇故事吧。</p>
          <div class="empty-state-actions">
            <button class="btn-primary" @click="goWrite">✍️ 写第一篇文章</button>
            <button class="btn-tonal" @click="router.push('/videos')">先去看视频</button>
          </div>
        </div>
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
          <div v-if="hotLoading" class="skeleton-list" aria-label="热门排行加载中">
            <div v-for="n in 3" :key="n" class="skeleton-line"></div>
          </div>
          <ol v-else class="hot-list">
            <li v-for="(hot, index) in hotArticles" :key="hot.id" @click="goToArticle(hot.id)">
              <span class="hot-rank" :class="{ top: index < 3 }">{{ index + 1 }}</span>
              <span class="hot-title">{{ hot.title }}</span>
              <span class="hot-views">👁 {{ formatCount(hot.viewCount) }}</span>
            </li>
          </ol>
          <p v-if="!hotLoading && !hotArticles.length" class="hot-empty">暂无热门文章</p>
        </div>

        <div v-if="tagsLoading || tagCloud.length" class="sidebar-section">
          <h3>🏷️ 标签云</h3>
          <div v-if="tagsLoading" class="skeleton-list" aria-label="标签云加载中">
            <div class="skeleton-line"></div>
            <div class="skeleton-line short"></div>
          </div>
          <div v-else class="tag-cloud">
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
          <div v-if="!categoriesLoaded" class="skeleton-list" aria-label="分类加载中">
            <div v-for="n in 3" :key="n" class="skeleton-line"></div>
          </div>
          <ul v-else class="category-list">
            <li v-for="category in categories" :key="category.id">
              <router-link :to="`/category/${category.id}`">{{ category.name }}</router-link>
            </li>
          </ul>
          <p v-if="categoriesLoaded && !categories.length" class="hot-empty">暂无分类</p>
        </div>

        <div class="sidebar-section">
          <h3>📊 统计信息</h3>
          <div class="stats">
            <div class="stat-item">
              <span class="stat-value">{{ articlesLoaded ? total : '—' }}</span>
              <span class="stat-label">文章数</span>
            </div>
            <div class="stat-item">
              <span class="stat-value">{{ categoriesLoaded ? categories.length : '—' }}</span>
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
const articlesLoaded = ref(false)
const categoriesLoaded = ref(false)
const hotLoading = ref(true)
const recommendLoading = ref(true)
const shortsLoading = ref(true)
const tagsLoading = ref(true)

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
      articlesLoaded.value = true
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
    if (res.success) {
      categories.value = res.data || []
      categoriesLoaded.value = true
    }
  } catch (err) {
    console.error('加载分类失败:', err)
    categoriesLoaded.value = true
  }
}

const loadHotArticles = async () => {
  hotLoading.value = true
  try {
    const res = await getHotArticles(5)
    if (res.success) hotArticles.value = res.data || []
  } catch (err) {
    console.error('加载热门文章失败:', err)
  } finally {
    hotLoading.value = false
  }
}

// 为你推荐：登录按兴趣推荐，游客/冷启动时后端回退热门；接口异常时用热门兜底
const loadRecommendations = async () => {
  recommendLoading.value = true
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
  } finally {
    recommendLoading.value = false
  }
}

const loadShorts = async () => {
  shortsLoading.value = true
  try {
    const res = await getVideoList({ shortOnly: true, sort: 'hot', page: 1, size: 12 })
    if (res.success) shorts.value = res.data || []
  } catch (err) {
    console.error('加载短视频失败:', err)
  } finally {
    shortsLoading.value = false
  }
}

const loadTagCloud = async () => {
  tagsLoading.value = true
  try {
    const res = await getTagCloud()
    if (res.success) tagCloud.value = res.data || []
  } catch (err) {
    console.error('加载标签云失败:', err)
  } finally {
    tagsLoading.value = false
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
  position: relative;
  overflow: hidden;
  text-align: center;
  padding: var(--md-space-7) 24px var(--md-space-6);
  border-radius: var(--md-radius-dialog);
  border: 1px solid color-mix(in srgb, var(--md-outline-variant) 55%, transparent);
  background: linear-gradient(135deg, var(--md-primary-container) 0%, var(--md-tertiary-container) 100%);
  box-shadow: var(--md-shadow-2);
  margin-bottom: var(--md-space-3);
}
/* 本站场景插画作氛围背景层，渐变蒙版保证文字可读（深色下蒙版更重） */
.hero-bg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: 68% 82%;
  opacity: 0.5;
  pointer-events: none;
}
.hero::after {
  content: '';
  position: absolute;
  inset: 0;
  background:
    radial-gradient(560px 260px at 50% -40px, color-mix(in srgb, var(--md-primary) 22%, transparent), transparent 70%),
    linear-gradient(180deg,
      color-mix(in srgb, var(--md-surface) 58%, transparent) 0%,
      color-mix(in srgb, var(--md-surface) 30%, transparent) 55%,
      color-mix(in srgb, var(--md-surface) 66%, transparent) 100%);
  pointer-events: none;
}
html.dark .hero-bg { opacity: 0.34; }
html.dark .hero::after {
  background:
    radial-gradient(560px 280px at 50% -40px, color-mix(in srgb, var(--md-primary) 26%, transparent), transparent 70%),
    linear-gradient(180deg,
      color-mix(in srgb, var(--md-surface) 66%, transparent) 0%,
      color-mix(in srgb, var(--md-surface) 42%, transparent) 55%,
      color-mix(in srgb, var(--md-surface) 74%, transparent) 100%);
}
.hero-inner {
  position: relative;
  z-index: 1;
  animation: card-in var(--md-motion-slow) var(--md-ease-out) both;
}
.hero-eyebrow {
  display: inline-flex;
  align-items: center;
  min-height: 32px;
  padding: 5px 16px;
  border-radius: var(--md-radius-full);
  background: var(--md-glass-strong);
  backdrop-filter: blur(10px);
  -webkit-backdrop-filter: blur(10px);
  border: 1px solid color-mix(in srgb, var(--md-outline-variant) 65%, transparent);
  color: var(--md-on-surface-variant);
  font-size: var(--md-type-label);
  font-weight: 700;
  letter-spacing: 0.06em;
}
.hero-title {
  margin-top: var(--md-space-4);
  font-size: var(--md-type-display);
  font-weight: 800;
  line-height: 1.18;
  letter-spacing: 0.02em;
  color: var(--md-on-surface);
}
.hero-br { display: none; }
.hero-subtitle {
  margin-top: var(--md-space-3);
  font-size: 15px;
  line-height: 1.7;
  color: var(--md-on-surface-variant);
}
.hero-search {
  max-width: 620px;
  margin: var(--md-space-5) auto 0;
  text-align: left;
}
.hero-actions {
  display: flex;
  justify-content: center;
  gap: var(--md-space-3);
  margin-top: var(--md-space-5);
  flex-wrap: wrap;
}
.hero-stats {
  display: flex;
  justify-content: center;
  gap: clamp(28px, 7vw, 64px);
  margin-top: var(--md-space-6);
}
.hero-stat {
  display: flex;
  flex-direction: column-reverse;
  gap: 2px;
}
.hero-stat dd {
  font-size: 26px;
  font-weight: 800;
  line-height: 1.1;
  color: var(--md-on-surface);
  font-variant-numeric: tabular-nums;
}
.hero-stat dt {
  font-size: var(--md-type-caption);
  letter-spacing: 0.14em;
  color: var(--md-on-surface-variant);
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
  scroll-snap-type: x proximity;
  scrollbar-width: none;
}
.shorts-row::-webkit-scrollbar { display: none; }
.short-card {
  flex: none;
  width: 168px;
  scroll-snap-align: start;
}
.short-skeleton-cover {
  aspect-ratio: 9 / 16;
  height: auto;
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
.articles-list > *:nth-child(2) { animation-delay: 40ms; }
.articles-list > *:nth-child(3) { animation-delay: 80ms; }
.articles-list > *:nth-child(4) { animation-delay: 120ms; }
.articles-list > *:nth-child(5) { animation-delay: 160ms; }
.recommend-grid > *:nth-child(2) { animation-delay: 40ms; }
.recommend-grid > *:nth-child(3) { animation-delay: 80ms; }
.recommend-grid > *:nth-child(4) { animation-delay: 120ms; }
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
  border: 1px solid color-mix(in srgb, var(--md-outline-variant) 55%, transparent);
  box-shadow: var(--md-shadow-1);
  padding: 22px;
  border-radius: var(--md-radius-xl);
  margin-bottom: 20px;
}
.sidebar-section h3 {
  font-size: 16px;
  font-weight: 800;
  color: var(--md-on-surface);
  margin-bottom: 14px;
}
.hot-list {
  list-style: none;
}
.hot-list li {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: var(--md-touch);
  padding: 8px 8px;
  margin: 0 -8px;
  border-radius: var(--md-radius-md);
  border-bottom: 1px dashed color-mix(in srgb, var(--md-outline-variant) 65%, transparent);
  cursor: pointer;
  font-size: 14px;
  transition: background-color var(--md-motion-fast);
}
.hot-list li:hover { background: var(--md-state-hover-neutral); }
.hot-list li:active { background: var(--md-state-press); }
.hot-list li:last-child {
  border-bottom: none;
}
.hot-rank {
  flex: none;
  width: 24px;
  height: 24px;
  line-height: 24px;
  text-align: center;
  border-radius: var(--md-radius-sm);
  background: var(--md-surface-container-highest);
  color: var(--md-on-surface-variant);
  font-size: 12px;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}
.hot-rank.top {
  background: linear-gradient(140deg, var(--md-primary), var(--md-tertiary));
  color: #fff;
  box-shadow: var(--md-shadow-1);
}
.hot-list li:nth-child(1) .hot-rank { background: linear-gradient(140deg, #e8a13a, #d97b2f); }
.hot-list li:nth-child(2) .hot-rank { background: linear-gradient(140deg, #9aa3b2, #6e7787); }
.hot-list li:nth-child(3) .hot-rank { background: linear-gradient(140deg, #c98a5e, #a96a42); }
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
  border: 1px solid color-mix(in srgb, var(--md-outline-variant) 60%, transparent);
  background: var(--md-secondary-container);
  color: var(--md-on-secondary-container);
  min-height: 36px;
  padding: 6px 14px;
  border-radius: var(--md-radius-full);
  cursor: pointer;
  font-family: inherit;
  font-weight: 600;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  transition: transform var(--md-motion-fast), box-shadow var(--md-motion-fast), background-color var(--md-motion-fast);
}
.cloud-tag:hover {
  transform: translateY(-1px);
  box-shadow: var(--md-shadow-1);
}
.cloud-tag:active { transform: scale(0.96); }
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
  display: flex;
  align-items: center;
  min-height: var(--md-touch);
  padding: 8px 12px;
  border-radius: var(--md-radius-md);
  color: var(--md-on-surface);
  text-decoration: none;
  font-size: 14px;
  font-weight: 600;
  transition: background-color var(--md-motion-fast), color var(--md-motion-fast), transform var(--md-motion-fast);
}
.category-list li a:hover {
  background: var(--md-state-hover);
  color: var(--md-primary);
  transform: translateX(2px);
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
    padding: var(--md-space-6) 18px var(--md-space-5);
    border-radius: var(--md-radius-xl);
  }
  .hero-br { display: block; }
  .hero-stats { margin-top: var(--md-space-5); }
  .hero-stat dd { font-size: 22px; }
  .short-card {
    width: 132px;
  }
}
</style>
