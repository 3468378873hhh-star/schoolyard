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
        <router-link to="/" class="nav-item" :class="{ active: activeNav === 'home' }">首页</router-link>
        <router-link to="/videos" class="nav-item" :class="{ active: activeNav === 'videos' }">视频</router-link>
        <router-link to="/feed" class="nav-item" :class="{ active: activeNav === 'feed' }">动态</router-link>
        <router-link to="/search" class="nav-item" :class="{ active: activeNav === 'search' }">搜索</router-link>
        <span class="nav-divider"></span>
        <router-link
          v-for="category in categories"
          :key="category.id"
          :to="`/category/${category.id}`"
          class="nav-item nav-category"
          :class="{ active: activeNav === `category:${category.id}` }"
        >
          {{ category.name }}
        </router-link>
      </nav>
      <button
        class="btn-outline small palette-btn"
        title="快速搜索（Ctrl / ⌘ + K）"
        aria-label="快速搜索"
        @click="openPalette"
      >
        <span aria-hidden="true">🔍</span>
        <span class="palette-btn-text">搜索</span>
        <kbd class="palette-kbd">Ctrl K</kbd>
      </button>
      <button class="btn-outline small view-switch-btn" title="切换到移动版" aria-label="切换到移动版" @click="toggleViewMode">
        <span aria-hidden="true">📱</span><span class="view-switch-text">移动版</span>
      </button>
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
import { ref, computed, onMounted, onUnmounted, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { getCategories } from '../api/category'
import { getUnreadCount } from '../api/social'
import { logout as logoutApi } from '../api/user'
import { getCurrentUser } from '../utils/index.ts'
import UserAvatar from './UserAvatar.vue'
import { toggleViewMode } from '../utils/device.ts'

const router = useRouter()
const route = useRoute()
// 单一高亮（v2.5.0）：任一时刻最多一个导航项 active；
// 登录/注册/写文章等无对应顶栏项时不高亮任何项（不再误亮首页）
const activeNav = computed(() => {
  const path = route.path
  if (path === '/') return 'home'
  if (path === '/videos' || path.startsWith('/video/') || path === '/publish-video') return 'videos'
  if (path === '/feed') return 'feed'
  if (path === '/search') return 'search'
  const categoryMatch = path.match(/^\/category\/(\d+)$/)
  if (categoryMatch) return `category:${categoryMatch[1]}`
  return ''
})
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

const openPalette = () => {
  window.dispatchEvent(new CustomEvent('open-command-palette'))
}

const logout = async () => {
  // 先通知后端清除登录 Cookie（v2.8.1），失败也照常清本地状态
  try { await logoutApi() } catch { /* 静默 */ }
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
  background: var(--md-glass);
  backdrop-filter: blur(18px) saturate(1.5);
  -webkit-backdrop-filter: blur(18px) saturate(1.5);
  border-bottom: 1px solid color-mix(in srgb, var(--md-outline-variant) 65%, transparent);
}

.header-content {
  max-width: var(--md-content-max);
  margin: 0 auto;
  padding: 8px 20px;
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
  font-weight: 800;
  letter-spacing: 0.02em;
  min-height: var(--md-touch);
  text-decoration: none;
  white-space: nowrap;
}
.logo-mark {
  width: var(--md-touch);
  height: var(--md-touch);
  border-radius: var(--md-radius-md);
  background: linear-gradient(140deg, var(--md-primary-container), var(--md-tertiary-container));
  box-shadow: var(--md-shadow-1);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 19px;
}

.nav {
  flex: 1;
  min-width: 0;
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
  display: inline-flex;
  align-items: center;
  min-height: var(--md-touch);
  color: var(--md-on-surface-variant);
  text-decoration: none;
  font-size: 15px;
  padding: 8px 18px;
  border-radius: var(--md-radius-full);
  transition: background-color var(--md-motion-fast), color var(--md-motion-fast), transform var(--md-motion-fast);
  white-space: nowrap;
}
.nav-item:hover {
  background: var(--md-state-hover-neutral);
  color: var(--md-on-surface);
}
.nav-item:active { transform: scale(0.96); background: var(--md-state-press); }
.nav-item.active {
  background: var(--md-secondary-container);
  color: var(--md-on-secondary-container);
  font-weight: 700;
  box-shadow: var(--md-shadow-1);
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

.palette-btn { flex: none; gap: 8px; }
.view-switch-btn { flex: none; gap: 6px; }
.palette-kbd { font-size: 11px; opacity: 0.75; }
@media (max-width: 768px) {
  .palette-btn-text, .palette-kbd { display: none; }
  .palette-btn { padding: 7px 12px; }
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
  display: inline-flex;
  align-items: center;
  min-height: var(--md-touch);
  padding: 8px 14px;
  border-radius: var(--md-radius-full);
  white-space: nowrap;
  transition: background-color var(--md-motion-fast), transform var(--md-motion-fast);
}
.action-link:hover {
  background: var(--md-state-hover);
}
.action-link:active { transform: scale(0.96); }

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
  background: var(--md-state-hover-neutral);
}
.bell-link:active { background: var(--md-state-press); }
.bell-icon {
  font-size: 19px;
}
.bell-badge {
  position: absolute;
  top: 5px;
  right: 3px;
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
  align-items: center;
  justify-content: center;
  width: var(--md-touch);
  height: var(--md-touch);
  transition: background-color var(--md-motion-fast), transform var(--md-motion-fast);
}
.avatar-btn:hover { background: var(--md-state-hover-neutral); }
.avatar-btn:active { transform: scale(0.94); }
.user-dropdown {
  position: absolute;
  top: calc(100% + 10px);
  right: 0;
  width: 210px;
  background: var(--md-surface-container-lowest);
  border: 1px solid var(--md-outline-variant);
  border-radius: var(--md-radius-xl);
  box-shadow: var(--md-shadow-3);
  padding: 8px;
  animation: card-in var(--md-motion) var(--md-ease-out) both;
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
  width: 100%;
  text-align: left;
  display: flex;
  align-items: center;
  min-height: var(--md-touch);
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
  background: var(--md-state-hover-neutral);
}
.dropdown-item:active { background: var(--md-state-press); }
.dropdown-item.danger {
  color: var(--md-error);
}

@media (max-width: 900px) {
  .hide-mobile { display: none; }
}
@media (max-width: 768px) {
  .header-content {
    padding: 8px 12px;
    gap: 8px;
  }
  .logo-text { display: none; }
  .nav-item { padding: 7px 12px; font-size: 14px; }
  .user-actions { gap: 6px; }
  .user-actions .btn-primary.small,
  .user-actions .btn-tonal.small { padding: 7px 14px; }
}
@media (max-width: 380px) {
  .nav-item { padding: 7px 9px; font-size: 13px; }
  .logo-mark { width: 36px; height: 36px; }
}
</style>
