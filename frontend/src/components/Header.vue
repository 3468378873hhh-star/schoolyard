<template>
  <header class="header">
    <div class="header-content">
      <div class="logo">
        <router-link to="/">校园博客</router-link>
      </div>
      <nav class="nav">
        <router-link to="/" class="nav-item">首页</router-link>
        <router-link v-for="category in categories" :key="category.id" :to="`/category/${category.id}`" class="nav-item">
          {{ category.name }}
        </router-link>
      </nav>
      <div class="user-actions">
        <button v-if="!currentUser" @click="$router.push('/login')" class="login-btn">
          登录
        </button>
        <div v-else class="user-info">
          <router-link :to="`/profile/${currentUser.id}`" class="avatar-link">
            <img 
              v-if="currentUser.avatar" 
              :src="'http://localhost:8080' + currentUser.avatar" 
              :alt="currentUser.nickname" 
              class="user-avatar"
            />
            <img 
              v-else 
              src="https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=default%20user%20avatar%20portrait&image_size=square" 
              :alt="currentUser.nickname" 
              class="user-avatar"
            />
          </router-link>
          <span>{{ currentUser.nickname || currentUser.username }}</span>
          <button @click="goToAdmin" v-if="currentUser.role === 1" class="admin-btn">
            管理后台
          </button>
          <button @click="logout" class="logout-btn">
            退出
          </button>
        </div>
      </div>
    </div>
  </header>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { getCategories } from '../api/category'

const router = useRouter()
const categories = ref([])
const currentUser = ref(null)

onMounted(() => {
  loadCategories()
  const user = localStorage.getItem('user')
  if (user) {
    currentUser.value = JSON.parse(user)
  }
})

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

const goToAdmin = () => {
  router.push('/admin/articles')
}

const logout = () => {
  localStorage.removeItem('user')
  currentUser.value = null
  router.push('/')
}
</script>

<style scoped>
.header {
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  padding: 15px 0;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.1);
}

.header-content {
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 20px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: nowrap;
}

.logo a {
  color: white;
  font-size: 24px;
  font-weight: bold;
  text-decoration: none;
}

.nav {
  display: flex;
  gap: 30px;
  overflow-x: auto;
  overflow-y: hidden;
  white-space: nowrap;
  max-width: 500px;
  padding: 5px 0;
}

.nav::-webkit-scrollbar {
  height: 0;
  width: 0;
  background: transparent;
}

.nav-item {
  color: white;
  text-decoration: none;
  font-size: 16px;
  transition: opacity 0.3s;
}

.nav-item:hover {
  opacity: 0.8;
}

.user-actions {
  display: flex;
  align-items: center;
  gap: 15px;
}

.login-btn, .admin-btn, .logout-btn {
  padding: 8px 16px;
  border: none;
  border-radius: 20px;
  cursor: pointer;
  font-size: 14px;
  transition: background 0.3s;
}

.login-btn {
  background: white;
  color: #667eea;
}

.login-btn:hover {
  background: rgba(255, 255, 255, 0.9);
}

.user-info {
  display: flex;
  align-items: center;
  gap: 10px;
  color: white;
}

.avatar-link {
  display: inline-block;
}

.user-avatar {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  object-fit: cover;
  border: 2px solid white;
  cursor: pointer;
  transition: transform 0.3s;
}

.user-avatar:hover {
  transform: scale(1.1);
}

.admin-btn {
  background: #ff6b6b;
  color: white;
}

.admin-btn:hover {
  background: #ee5a5a;
}

.logout-btn {
  background: rgba(255, 255, 255, 0.2);
  color: white;
}

.logout-btn:hover {
  background: rgba(255, 255, 255, 0.3);
}
</style>