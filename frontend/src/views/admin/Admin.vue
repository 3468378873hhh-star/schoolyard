<template>
  <div class="admin-page">
    <aside class="sidebar">
      <div class="logo">校园博客管理后台</div>
      <nav class="nav">
        <router-link to="/admin/articles" class="nav-item" :class="{ active: currentRoute.startsWith('/admin/articles') }">
          📝 文章管理
        </router-link>
        <router-link to="/admin/categories" class="nav-item" :class="{ active: currentRoute.startsWith('/admin/categories') }">
          📁 分类管理
        </router-link>
        <router-link to="/admin/comments" class="nav-item" :class="{ active: currentRoute.startsWith('/admin/comments') }">
          💬 评论管理
        </router-link>
        <router-link to="/admin/users" class="nav-item" :class="{ active: currentRoute.startsWith('/admin/users') }">
          👥 用户管理
        </router-link>
      </nav>
      <button @click="logout" class="logout-btn">退出登录</button>
    </aside>
    <main class="main">
      <router-view />
    </main>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'

const router = useRouter()
const route = useRoute()
const currentRoute = ref('')

const updateRoute = () => {
  currentRoute.value = route.fullPath
}

onMounted(() => {
  updateRoute()
})

watch(() => route.fullPath, (newPath) => {
  currentRoute.value = newPath
})

const logout = () => {
  localStorage.removeItem('user')
  router.push('/login')
}
</script>

<style scoped>
.admin-page {
  display: flex;
  min-height: 100vh;
}

.sidebar {
  width: 250px;
  background: linear-gradient(180deg, #2d3748 0%, #1a202c 100%);
  color: white;
  padding: 20px;
}

.logo {
  font-size: 18px;
  font-weight: bold;
  margin-bottom: 30px;
  padding-bottom: 20px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.1);
}

.nav {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.nav-item {
  color: rgba(255, 255, 255, 0.8);
  text-decoration: none;
  padding: 12px 15px;
  border-radius: 8px;
  transition: background 0.3s;
}

.nav-item:hover {
  background: rgba(255, 255, 255, 0.1);
}

.nav-item.active {
  background: #667eea;
  color: white;
}

.logout-btn {
  margin-top: auto;
  margin-top: 30px;
  width: 100%;
  padding: 12px;
  background: #e53e3e;
  color: white;
  border: none;
  border-radius: 8px;
  cursor: pointer;
}

.logout-btn:hover {
  background: #c53030;
}

.main {
  flex: 1;
  padding: 20px;
  background: #f5f5f5;
}
</style>