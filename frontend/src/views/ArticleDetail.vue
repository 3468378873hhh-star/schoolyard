<template>
  <div class="article-detail">
    <div class="reading-progress" :style="{ width: readingProgress + '%' }"></div>
    <div v-if="article" class="article-content">
      <h1 class="article-title">{{ article.title }}</h1>
      <div class="article-meta">
        <span class="category">{{ getCategoryName(article.categoryId) }}</span>
        <span v-if="article.authorName" class="author">✍️ {{ article.authorName }}</span>
        <span class="views">👁️ {{ article.viewCount }}</span>
        <span class="likes">❤️ {{ article.likeCount }}</span>
        <span class="comments">💬 {{ article.commentCount }}</span>
        <span class="date">{{ formatDate(article.createdAt) }}</span>
      </div>
      
      <div v-if="article.coverImage" class="article-cover">
        <img :src="article.coverImage" :alt="article.title" />
      </div>
      
      <div class="article-body" v-html="article.content"></div>
      
      <div class="article-actions">
        <button @click="likeArticle" class="action-btn like-btn" :disabled="liked">
          ❤️ 点赞 ({{ article.likeCount }})
        </button>
      </div>
    </div>
    
    <div class="comments-section">
      <h3 class="comments-title">评论 ({{ comments.length }})</h3>
      
      <div v-if="currentUser" class="comment-form">
        <textarea v-model="newComment" placeholder="写下你的评论..." class="comment-input"></textarea>
        <button @click="submitComment" class="submit-btn">发表评论</button>
      </div>
      <div v-else class="login-tip">
        <router-link to="/login">请先登录</router-link> 后发表评论
      </div>
      
      <div class="comments-list">
        <div v-for="comment in comments" :key="comment.id" class="comment-item">
          <div class="comment-content">{{ comment.content }}</div>
          <div class="comment-meta">
            <span>用户{{ comment.userId }}</span>
            <span>{{ formatDate(comment.createdAt) }}</span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import { getArticleById, likeArticle as likeArticleApi } from '../api/article'
import { getCategories } from '../api/category'
import { getCommentsByArticleId, createComment } from '../api/comment'

const route = useRoute()
const article = ref(null)
const categories = ref([])
const comments = ref([])
const newComment = ref('')
const currentUser = ref(null)
const readingProgress = ref(0)
const liked = ref(false)

onMounted(() => {
  const articleId = route.params.id
  loadArticle(articleId)
  loadCategories()
  loadComments(articleId)
  
  const user = localStorage.getItem('user')
  if (user) {
    currentUser.value = JSON.parse(user)
  }
  window.addEventListener('scroll', updateReadingProgress, { passive: true })
  updateReadingProgress()
})

onUnmounted(() => {
  window.removeEventListener('scroll', updateReadingProgress)
})

const updateReadingProgress = () => {
  const scrollable = document.documentElement.scrollHeight - window.innerHeight
  readingProgress.value = scrollable > 0
    ? Math.min(100, Math.max(0, (window.scrollY / scrollable) * 100))
    : 0
}

const loadArticle = async (id) => {
  try {
    const res = await getArticleById(id)
    if (res.success) {
      article.value = res.data
    }
  } catch (err) {
    console.error('加载文章失败:', err)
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

const loadComments = async (articleId) => {
  try {
    const res = await getCommentsByArticleId(articleId)
    if (res.success) {
      comments.value = res.data
    }
  } catch (err) {
    console.error('加载评论失败:', err)
  }
}

const getCategoryName = (categoryId) => {
  const category = categories.value.find(c => c.id === categoryId)
  return category ? category.name : '未知分类'
}

const formatDate = (dateStr) => {
  if (!dateStr) return ''
  const date = new Date(dateStr)
  return date.toLocaleDateString('zh-CN')
}

const likeArticle = async () => {
  if (!article.value || liked.value) return
  try {
    const res = await likeArticleApi(article.value.id)
    if (res.success) {
      article.value.likeCount = res.data.likeCount
      liked.value = true
    }
  } catch (err) {
    console.error('点赞失败:', err)
  }
}

const submitComment = async () => {
  if (!newComment.value.trim()) return
  
  try {
    const res = await createComment({
      articleId: article.value.id,
      userId: currentUser.value.id,
      content: newComment.value,
      parentId: 0
    })
    
    if (res.success) {
      newComment.value = ''
      loadComments(article.value.id)
    }
  } catch (err) {
    console.error('发表评论失败:', err)
  }
}
</script>

<style scoped>
.article-detail {
  max-width: 800px;
  margin: 0 auto;
}

.article-content {
  background: white;
  padding: 30px;
  border-radius: 10px;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.05);
  margin-bottom: 30px;
}

.article-title {
  font-size: 28px;
  color: #333;
  margin-bottom: 20px;
}

.article-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 15px;
  color: #999;
  font-size: 14px;
  margin-bottom: 20px;
}

.category {
  background: #667eea;
  color: white;
  padding: 5px 12px;
  border-radius: 15px;
}

.article-cover {
  margin-bottom: 20px;
}

.article-cover img {
  width: 100%;
  max-height: 400px;
  object-fit: cover;
  border-radius: 8px;
}

.article-body {
  line-height: 1.8;
  color: #333;
  font-size: 16px;
}

.article-body p {
  margin-bottom: 15px;
}

.article-actions {
  margin-top: 30px;
  padding-top: 20px;
  border-top: 1px solid #eee;
}

.action-btn {
  padding: 10px 20px;
  border: none;
  border-radius: 25px;
  cursor: pointer;
  font-size: 14px;
  transition: background 0.3s;
}

.like-btn {
  background: #ffeaea;
  color: #ff6b6b;
}

.like-btn:hover {
  background: #ffd6d6;
}

.comments-section {
  background: white;
  padding: 30px;
  border-radius: 10px;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.05);
}

.comments-title {
  font-size: 20px;
  margin-bottom: 20px;
}

.comment-form {
  margin-bottom: 20px;
}

.comment-input {
  width: 100%;
  height: 100px;
  padding: 15px;
  border: 1px solid #ddd;
  border-radius: 8px;
  resize: none;
  font-size: 14px;
  margin-bottom: 10px;
}

.submit-btn {
  float: right;
  background: #667eea;
  color: white;
  padding: 10px 25px;
  border: none;
  border-radius: 20px;
  cursor: pointer;
  transition: background 0.3s;
}

.submit-btn:hover {
  background: #5568d3;
}

.login-tip {
  margin-bottom: 20px;
  color: #999;
}

.login-tip a {
  color: #667eea;
  text-decoration: none;
}

.comments-list {
  clear: both;
}

.comment-item {
  padding: 15px 0;
  border-bottom: 1px solid #eee;
}

.comment-item:last-child {
  border-bottom: none;
}

.comment-content {
  color: #333;
  margin-bottom: 10px;
}

.comment-meta {
  color: #999;
  font-size: 13px;
}

.comment-meta span {
  margin-right: 15px;
}

.reading-progress {
  position: fixed;
  top: 0;
  left: 0;
  height: 3px;
  background: linear-gradient(90deg, #667eea, #764ba2);
  z-index: 1000;
  transition: width 0.1s linear;
}

.like-btn:disabled {
  opacity: 0.6;
  cursor: default;
}
</style>