<template>
  <div class="home-page">
    <div class="search-section">
      <div class="search-box">
        <input 
          v-model="searchKeyword" 
          type="text" 
          placeholder="搜索文章标题、内容..." 
          class="search-input"
          @keyup.enter="handleSearch"
        />
        <button @click="handleSearch" class="search-btn">🔍 搜索</button>
      </div>
    </div>
    
    <div class="content-wrapper">
      <div class="articles-section">
        <h2 class="section-title">最新文章</h2>
        <div class="articles-list">
          <div v-for="article in articles" :key="article.id" class="article-card" @click="goToArticle(article.id)">
            <img :src="article.coverImage" :alt="article.title" class="article-cover" />
            <div class="article-info">
              <h3 class="article-title">{{ article.title }}</h3>
              <p class="article-summary">{{ article.summary }}</p>
              <div class="article-meta">
                <span class="category">{{ getCategoryName(article.categoryId) }}</span>
                <span v-if="article.authorName" class="author">✍️ {{ article.authorName }}</span>
                <span class="views">👁️ {{ article.viewCount }}</span>
                <span class="likes">❤️ {{ article.likeCount }}</span>
                <span class="comments">💬 {{ article.commentCount }}</span>
              </div>
            </div>
          </div>
        </div>
        <el-pagination
          v-if="!searching && total > pageSize"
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
          <h3>🔥 热门文章</h3>
          <ol class="hot-list">
            <li v-for="(hot, index) in hotArticles" :key="hot.id" @click="goToArticle(hot.id)">
              <span class="hot-rank" :class="{ top: index < 3 }">{{ index + 1 }}</span>
              <span class="hot-title">{{ hot.title }}</span>
              <span class="hot-views">👁️ {{ hot.viewCount }}</span>
            </li>
          </ol>
          <p v-if="!hotArticles.length" class="hot-empty">暂无热门文章</p>
        </div>
        <div class="sidebar-section">
          <h3>热门分类</h3>
          <ul class="category-list">
            <li v-for="category in categories" :key="category.id">
              <router-link :to="`/category/${category.id}`">
                {{ category.name }}
              </router-link>
            </li>
          </ul>
        </div>
        <div class="sidebar-section">
          <h3>统计信息</h3>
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
import { getArticles, getHotArticles, searchArticles } from '../api/article'
import { getCategories } from '../api/category'

const router = useRouter()
const articles = ref([])
const categories = ref([])
const searchKeyword = ref('')
const currentPage = ref(1)
const pageSize = ref(5)
const total = ref(0)
const searching = ref(false)
const hotArticles = ref([])

onMounted(() => {
  loadArticles()
  loadCategories()
  loadHotArticles()
})

const loadArticles = async () => {
  try {
    const res = await getArticles({ page: currentPage.value, size: pageSize.value })
    if (res.success) {
      articles.value = res.data
      total.value = res.total ?? res.data.length
    }
  } catch (err) {
    console.error('加载文章失败:', err)
  }
}

const handlePageChange = (page) => {
  currentPage.value = page
  loadArticles()
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

const loadHotArticles = async () => {
  try {
    const res = await getHotArticles(5)
    if (res.success) {
      hotArticles.value = res.data
    }
  } catch (err) {
    console.error('加载热门文章失败:', err)
  }
}

const handleSearch = async () => {
  if (!searchKeyword.value.trim()) {
    searching.value = false
    currentPage.value = 1
    loadArticles()
    return
  }
  searching.value = true
  try {
    const res = await searchArticles(searchKeyword.value)
    if (res.success) {
      articles.value = res.data
    }
  } catch (err) {
    console.error('搜索失败:', err)
  }
}

const loadCategories = async () => {
  try {
    const res = await getCategories()
    if (res.success) {
      categories.value = res.data
    }
  } catch (err) {
    console.error('加载分类失败:', err)
  }
}

const getCategoryName = (categoryId) => {
  const category = categories.value.find(c => c.id === categoryId)
  return category ? category.name : '未知分类'
}

const goToArticle = (id) => {
  router.push(`/article/${id}`)
}
</script>

<style scoped>
.home-page {
  padding: 20px 0;
}

.search-section {
  margin-bottom: 30px;
}

.search-box {
  display: flex;
  justify-content: center;
  gap: 10px;
}

.search-input {
  width: 400px;
  padding: 12px 15px;
  border: 2px solid #e0e0e0;
  border-radius: 25px;
  font-size: 16px;
  outline: none;
  transition: border-color 0.3s;
}

.search-input:focus {
  border-color: #667eea;
}

.search-btn {
  padding: 12px 30px;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  color: white;
  border: none;
  border-radius: 25px;
  font-size: 16px;
  cursor: pointer;
  transition: transform 0.3s, box-shadow 0.3s;
}

.search-btn:hover {
  transform: translateY(-2px);
  box-shadow: 0 4px 15px rgba(102, 126, 234, 0.4);
}

.content-wrapper {
  display: flex;
  gap: 30px;
}

.articles-section {
  flex: 1;
}

.section-title {
  font-size: 24px;
  margin-bottom: 20px;
  padding-bottom: 10px;
  border-bottom: 2px solid #667eea;
}

.articles-list {
  display: grid;
  gap: 20px;
}

.article-card {
  display: flex;
  gap: 20px;
  background: white;
  padding: 20px;
  border-radius: 10px;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.05);
  cursor: pointer;
  transition: transform 0.3s, box-shadow 0.3s;
}

.article-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 5px 20px rgba(0, 0, 0, 0.1);
}

.article-cover {
  width: 200px;
  height: 150px;
  object-fit: cover;
  border-radius: 8px;
}

.article-info {
  flex: 1;
  display: flex;
  flex-direction: column;
}

.article-title {
  font-size: 20px;
  color: #333;
  margin-bottom: 10px;
  flex: 1;
}

.article-summary {
  color: #666;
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
  color: #999;
  font-size: 13px;
}

.category {
  background: #f0f0f0;
  padding: 3px 10px;
  border-radius: 10px;
}

.sidebar {
  width: 280px;
}

.sidebar-section {
  background: white;
  padding: 20px;
  border-radius: 10px;
  margin-bottom: 20px;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.05);
}

.sidebar-section h3 {
  font-size: 16px;
  margin-bottom: 15px;
  padding-bottom: 10px;
  border-bottom: 1px solid #eee;
}

.category-list {
  list-style: none;
}

.category-list li {
  margin-bottom: 10px;
}

.category-list li a {
  color: #333;
  text-decoration: none;
  transition: color 0.3s;
}

.category-list li a:hover {
  color: #667eea;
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
  font-size: 24px;
  font-weight: bold;
  color: #667eea;
}

.stat-label {
  font-size: 12px;
  color: #999;
}

.home-pagination {
  margin-top: 24px;
  justify-content: center;
}

.hot-list {
  list-style: none;
}

.hot-list li {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 0;
  border-bottom: 1px dashed #eee;
  cursor: pointer;
  font-size: 14px;
}

.hot-list li:last-child {
  border-bottom: none;
}

.hot-rank {
  flex: none;
  width: 20px;
  height: 20px;
  line-height: 20px;
  text-align: center;
  border-radius: 6px;
  background: #f0f0f0;
  color: #999;
  font-size: 12px;
  font-weight: bold;
}

.hot-rank.top {
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  color: #fff;
}

.hot-title {
  flex: 1;
  color: #333;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.hot-list li:hover .hot-title {
  color: #667eea;
}

.hot-views {
  flex: none;
  color: #999;
  font-size: 12px;
}

.hot-empty {
  color: #999;
  font-size: 13px;
}
</style>