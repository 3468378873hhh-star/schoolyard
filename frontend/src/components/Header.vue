<template>
  <header class="header">
    <div class="header-content">
      <div class="logo">
        <router-link to="/">
          <span class="logo-mark">🎓</span>
          <span class="logo-text">校园博客</span>
        </router-link>
      </div>
      <nav class="nav">
        <router-link to="/" class="nav-item" :class="{ active: route.path === '/' }">首页</router-link>
        <router-link to="/videos" class="nav-item" :class="{ active: route.path.startsWith('/video') }">视频</router-link>
        <router-link to="/feed" class="nav-item" :class="{ active: route.path === '/feed' }">动态</router-link>
        <router-link to="/search" class="nav-item" :class="{ active: route.path === '/search' }">搜索</router-link>
        <span class="nav-divider"></span>
        <router-link
          v-for="category in categories"
          :key="category.id"
          :to="`/category/${category.id}`"
          class="nav-item nav-category"
          :class="{ active: route.path === `/category/${category.id}` }"
        >
          {{ category.name }}
        </router-link>
      </nav>
      <div class="user-actions">
        <template v-if="!currentUser">
          <button class="btn-tonal small" @click="router.push('/register')">注册</button>
          <button class="btn-primary small" @click="router.push('/login')">登录</button>
        </template>
        <template v-else>
          <router-link to="/write" class="action-link hide-mobile" title="写文章">✍️ 写文章</router-link>
          <router-link to="/publish-video" class="action-link hide-mobile" title="发布视频">🎬 发布视频</router-link>
          <router-link to="/notifications" class="bell-link" title="通知">
            <span class="bell-icon">🔔</span>
            <span v-if="unreadCount > 0" class="bell-badge">{{ unreadCount > 99 ? '99+' : unreadCount }}</span>
          </router-link>
          <div class="user-menu" ref="menuRef">
            <button class="avatar-btn" @click="menuOpen = !menuOpen">
              <UserAvatar :avatar="currentUser.avatar" :name="currentUser.nickname || currentUser.username" :size="38" />
            </button>
            <div v-if="menuOpen" class="user-dropdown">
              <div class="dropdown-head">
                <div class="dropdown-name">{{ currentUser.nickname || currentUser.username }}</div>
                <div class="dropdown-sub">@{{ currentUser.username }}</div>
              </div>
              <router-link :to="`/channel/${currentUser.id}`" class="dropdown-item" @click="menuOpen = false">📺 我的频道</router-link>
              <router-link :to="`/profile/${currentUser.id}`" class="dropdown-item" @click="menuOpen = false">👤 个人资料</router-link>
              <router-link to="/favorites" class="dropdown-item" @click="menuOpen = false">⭐ 我的收藏</router-link>
              <router-link to="/write" class="dropdown-item" @click="menuOpen = false">✍️ 写文章</router-link>
              <router-link to="/publish-video" class="dropdown-item" @click="menuOpen = false">🎬 发布视频</router-link>
              <router-link v-if="currentUser.role === 1" to="/admin/articles" class="dropdown-item" @click="menuOpen = false">🛠️ 管理后台</router-link>
              <button class="dropdown-item danger" @click="logout">退出登录</button>
            </div>
          </div>
        </template>
      </div>
    </div>
  </header>
</template>

<script setup>
import { ref, onMounted, onUnmounted, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { getCategories } from '../api/category'
import { getUnreadCount } from '../api/social'
import { getCurrentUser } from '../utils'
import UserAvatar from './UserAvatar.vue'

const router = useRouter()
const route = useRoute()
const categories = ref([])
const currentUser = ref(null)
const unreadCount = ref(0)
const menuOpen = ref(false)
const menuRef = ref(null)
let pollTimer = null

const refreshUser = () => {
  currentUser.value = getCurrentUser()
}

const loadCategories = async () => {
  try {
    const res = await getCategories()
    if (res.success) categories.value = res.data || []
  } catch (err) {
    console.error('加载分类失败:', err)
  }
}

const loadUnread = async () => {
  if (!currentUser.value) {
    unreadCount.value = 0
    return
  }
  try {
    const res = await getUnreadCount(currentUser.value.id)
    if (res.success && res.data) unreadCount.value = res.data.count || 0
  } catch {
    // 通知接口不可用时静默，不影响顶栏
  }
}

const onDocClick = (e) => {
  if (menuRef.value && !menuRef.value.contains(e.target)) menuOpen.value = false
}

onMounted(() => {
  refreshUser()
  loadCategories()
  loadUnread()
  pollTimer = setInterval(loadUnread, 60000)
  document.addEventListener('click', onDocClick)
})

onUnmounted(() => {
  if (pollTimer) clearInterval(pollTimer)
  document.removeEventListener('click', onDocClick)
})

// 路由变化时刷新登录态与未读数（登录/退出、读完通知后角标即时更新）
watch(() => route.fullPath, () => {
  refreshUser()
  loadUnread()
  menuOpen.value = false
})

const logout = () => {
  localStorage.removeItem('user')
  currentUser.value = null
  unreadCount.value = 0
  menuOpen.value = false
  router.push('/')
}
</script>

<style scoped>
.header {
  position: sticky;
  top: 0;
  z-index: 900;
  background: color-mix(in srgb, var(--md-surface) 78%, transparent);
  backdrop-filter: blur(14px);
  -webkit-backdrop-filter: blur(14px);
  border-bottom: 1px solid var(--md-outline-variant);
}

.header-content {
  max-width: 1240px;
  margin: 0 auto;
  padding: 10px 20px;
  display: flex;
  align-items: center;
  gap: 20px;
}

.logo a {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--md-on-surface);
  font-size: 20px;
  font-weight: 700;
  text-decoration: none;
  white-space: nowrap;
}
.logo-mark {
  width: 38px;
  height: 38px;
  border-radius: 12px;
  background: var(--md-primary-container);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 19px;
}

.nav {
  flex: 1;
  display: flex;
  align-items: center;
  gap: 4px;
  overflow-x: auto;
  scrollbar-width: none;
  padding: 2px;
}
.nav::-webkit-scrollbar { display: none; }

.nav-item {
  flex: none;
  color: var(--md-on-surface-variant);
  text-decoration: none;
  font-size: 15px;
  padding: 8px 18px;
  border-radius: 999px;
  transition: all 0.2s;
  white-space: nowrap;
}
.nav-item:hover {
  background: var(--md-surface-container-high);
  color: var(--md-on-surface);
}
.nav-item.active {
  background: var(--md-secondary-container);
  color: var(--md-on-secondary-container);
  font-weight: 700;
}
.nav-category {
  font-size: 14px;
  padding: 8px 13px;
}
.nav-divider {
  flex: none;
  width: 1px;
  height: 20px;
  background: var(--md-outline-variant);
  margin: 0 6px;
}

.user-actions {
  flex: none;
  display: flex;
  align-items: center;
  gap: 10px;
}

.action-link {
  color: var(--md-primary);
  text-decoration: none;
  font-size: 14px;
  font-weight: 600;
  padding: 8px 14px;
  border-radius: 999px;
  white-space: nowrap;
  transition: background 0.2s;
}
.action-link:hover {
  background: var(--md-primary-container);
}

.bell-link {
  position: relative;
  width: 40px;
  height: 40px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  text-decoration: none;
  transition: background 0.2s;
}
.bell-link:hover {
  background: var(--md-surface-container-high);
}
.bell-icon {
  font-size: 19px;
}
.bell-badge {
  position: absolute;
  top: 1px;
  right: -1px;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 999px;
  background: var(--md-error);
  color: #fff;
  font-size: 11px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}
html.dark .bell-badge {
  color: #601410;
}

.user-menu {
  position: relative;
}
.avatar-btn {
  border: none;
  background: transparent;
  cursor: pointer;
  padding: 0;
  border-radius: 50%;
  display: flex;
}
.user-dropdown {
  position: absolute;
  top: calc(100% + 10px);
  right: 0;
  width: 210px;
  background: var(--md-surface-container-lowest);
  border: 1px solid var(--md-outline-variant);
  border-radius: var(--md-radius-lg);
  box-shadow: 0 14px 36px rgba(0, 0, 0, 0.18);
  padding: 8px;
  z-index: 950;
}
.dropdown-head {
  padding: 8px 12px 10px;
  border-bottom: 1px solid var(--md-outline-variant);
  margin-bottom: 6px;
}
.dropdown-name {
  font-weight: 700;
  color: var(--md-on-surface);
  font-size: 15px;
}
.dropdown-sub {
  font-size: 12px;
  color: var(--md-on-surface-variant);
}
.dropdown-item {
  display: block;
  width: 100%;
  text-align: left;
  padding: 9px 12px;
  border: none;
  background: transparent;
  border-radius: var(--md-radius-md);
  color: var(--md-on-surface);
  text-decoration: none;
  font-size: 14px;
  cursor: pointer;
  font-family: inherit;
}
.dropdown-item:hover {
  background: var(--md-surface-container);
}
.dropdown-item.danger {
  color: var(--md-error);
}

@media (max-width: 900px) {
  .hide-mobile { display: none; }
}
@media (max-width: 768px) {
  .header-content {
    padding: 8px 14px;
    gap: 10px;
  }
  .logo-text { display: none; }
  .nav-item { padding: 7px 13px; font-size: 14px; }
}
</style>
