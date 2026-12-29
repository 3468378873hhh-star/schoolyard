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
import { logout as logoutApi } from '../../api/user'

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

const logout = async () => {
  try { await logoutApi() } catch { /* 静默 */ }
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
  background: radial-gradient(420px 260px at 110% -10%, rgba(198,242,78,0.28), transparent 60%), linear-gradient(180deg, #17171a 0%, #0e0e10 100%);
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
  background: var(--v3-accent);
  color: #111110;
}

.logout-btn {
  margin-top: auto;
  margin-top: 30px;
  width: 100%;
  padding: 12px;
  background: #d92d20;
  color: white;
  border: none;
  border-radius: 8px;
  cursor: pointer;
}

.logout-btn:hover {
  background: #b42318;
}

.main {
  flex: 1;
  padding: 20px;
  background: var(--v3-soft);
}

/* v3.0.0 后台统一 */
button { border-radius: 999px !important; font-family: inherit; }
input, select, textarea { border-radius: 12px !important; background: var(--v3-card); color: var(--v3-ink); }


.admin-main, .main-content { background: var(--v3-bg); color: var(--v3-ink); }
.nav-item { border-radius: 999px; }
.nav-item.active { background: var(--v3-accent); color: #111110; font-weight: 800; }

</style>