<template>
  <div class="category-page">
    <h1 class="category-title">{{ categoryName }}</h1>
    
    <div class="articles-list">
      <router-link v-for="article in articles" :key="article.id" :to="`/article/${article.id}`" class="article-card">
        <img v-if="articleCover(article) && !failedCovers[article.id]" :src="resolveMediaUrl(articleCover(article))" :alt="article.title" class="article-cover" loading="lazy" decoding="async" @error="failedCovers = { ...failedCovers, [article.id]: true }" />
        <div v-else class="article-cover cover-gradient" :style="gradientStyle(article.coverGradient, article.id)">
          <span class="cover-letter">{{ (article.title || '文').charAt(0) }}</span>
        </div>
        <div class="article-info">
          <h3 class="article-title">{{ article.title }}</h3>
          <p class="article-summary">{{ article.summary }}</p>
          <div class="article-meta">
            <span class="views">👁️ {{ article.viewCount }}</span>
            <span class="comments">💬 {{ article.commentCount }}</span>
            <span class="date">{{ formatDate(article.createdAt) }}</span>
          </div>
        </div>
      </router-link>
    </div>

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
    <div v-else-if="articles.length === 0" class="empty-state">
      <div class="empty-state-icon">📭</div>
      <div class="empty-state-title">该分类暂无文章</div>
      <p class="empty-state-text">这里还空着，来写下这个分类的第一篇文章吧。</p>
      <div class="empty-state-actions">
        <router-link to="/write" class="btn-primary">✍️ 写第一篇文章</router-link>
        <router-link to="/" class="btn-tonal">回首页看看</router-link>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getArticles } from '../api/article'
import { getCategoryById } from '../api/category'
import { gradientStyle, resolveMediaUrl, articleCover } from '../utils'

const route = useRoute()
const articles = ref([])
const categoryName = ref('')
const failedCovers = ref({})
const loading = ref(true)

// 分类间切换时组件会被 Vue 复用（顶栏分类常驻），必须监听参数变化重新加载，
// 否则点了新分类页面不更新、刷新才好。loadSeq 防快速切换时旧请求覆盖新结果。
let loadSeq = 0
const loadCategory = (id) => {
  const categoryId = parseInt(id)
  if (!categoryId) return
  const seq = ++loadSeq
  articles.value = []
  categoryName.value = ''
  failedCovers.value = {}
  loadArticles(categoryId, seq)
  loadCategoryName(categoryId, seq)
}

onMounted(() => loadCategory(route.params.id))
watch(() => route.params.id, (id) => {
  if (id && route.path.startsWith('/category/')) loadCategory(id)
})

const loadArticles = async (categoryId, seq) => {
  loading.value = true
  try {
    const res = await getArticles({ categoryId, page: 1, size: 50 })
    if (seq === loadSeq && res.success) {
      articles.value = res.data
    }
  } catch (err) {
    console.error('加载文章失败:', err)
  } finally {
    if (seq === loadSeq) loading.value = false
  }
}

const loadCategoryName = async (categoryId, seq) => {
  try {
    const res = await getCategoryById(categoryId)
    if (seq === loadSeq && res.success) {
      categoryName.value = res.data.name
    }
  } catch (err) {
    console.error('加载分类信息失败:', err)
  }
}

const formatDate = (dateStr) => {
  if (!dateStr) return ''
  const date = new Date(dateStr)
  return date.toLocaleDateString('zh-CN')
}
</script>

<style scoped>
.category-page {
  max-width: 800px;
  margin: 0 auto;
}

.category-title {
  font-size: 28px;
  margin-bottom: 30px;
  padding-bottom: 15px;
  border-bottom: 2px solid var(--v3-ink);
}

.articles-list {
  display: grid;
  gap: 20px;
}

.article-card {
  display: flex;
  gap: 20px;
  background: var(--md-surface-container-low);
  padding: 20px;
  border-radius: 10px;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.05);
  cursor: pointer;
  transition: transform 0.3s, box-shadow 0.3s;
  text-decoration: none;
  color: inherit;
  -webkit-tap-highlight-color: transparent;
  touch-action: manipulation;
}
.article-cover {
  pointer-events: none;
}

.article-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 5px 20px rgba(0, 0, 0, 0.1);
}

.article-cover {
  width: 180px;
  height: 130px;
  object-fit: cover;
  object-position: left center;
  border-radius: var(--md-radius-md);
}

.article-info {
  flex: 1;
  display: flex;
  flex-direction: column;
}

.article-title {
  font-size: 18px;
  color: var(--v3-ink);
  margin-bottom: 10px;
}

.article-summary {
  color: var(--v3-muted);
  font-size: 14px;
  line-height: 1.6;
  margin-bottom: 15px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.article-meta {
  display: flex;
  gap: 15px;
  color: var(--v3-muted);
  font-size: 13px;
}

.empty-tip {
  text-align: center;
  padding: 50px;
  color: var(--v3-muted);
}
.cover-gradient {
  display: flex;
  align-items: center;
  justify-content: center;
}
.cover-letter {
  font-size: 44px;
  font-weight: 700;
  color: rgba(255, 255, 255, 0.85);
}

/* v3.0.0 */
.category-page { max-width: 960px; }
.category-title { font-size: clamp(32px, 5vw, 48px); font-weight: 900; letter-spacing: -0.03em; line-height: 1.15; border-bottom: 1px solid var(--v3-line); padding-bottom: 20px; }
.article-card { border: 1px solid var(--v3-line); border-radius: 24px; box-shadow: none; background: var(--v3-card); }
.article-card:hover { border-color: var(--v3-ink); box-shadow: var(--md-shadow-2); }
.article-title { font-weight: 900; letter-spacing: -0.015em; }

</style>