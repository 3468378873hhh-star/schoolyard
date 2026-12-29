<template>
  <header class="header">
    <div class="header-content">
      <router-link to="/" class="logo" aria-label="校园博客首页">
        <span class="logo-mark">校</span>
        <span class="logo-text">校园博客</span>
        <span class="logo-serif serif-it">Campus Journal</span>
      </router-link>
      <nav class="nav" aria-label="主导航">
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
        >{{ category.name }}</router-link>
      </nav>
      <button class="icon-pill" title="快速搜索（Ctrl / ⌘ + K）" aria-label="快速搜索" @click="openPalette">
        <span aria-hidden="true">⌕</span><span class="palette-btn-text">搜索</span><kbd>Ctrl K</kbd>
      </button>
      <button class="icon-pill theme-pill" :title="darkMode ? '切换浅色模式' : '切换深色模式'" :aria-label="darkMode ? '切换浅色模式' : '切换深色模式'" @click="toggleDarkMode">
        <span aria-hidden="true">{{ darkMode ? '☀' : '☾' }}</span><span class="palette-btn-text">{{ darkMode ? '浅色' : '深色' }}</span>
      </button>
      <button class="icon-pill view-switch-btn" title="切换到移动版" aria-label="切换到移动版" @click="toggleViewMode">
        <span aria-hidden="true">▭</span><span class="view-switch-text">移动版</span>
      </button>
      <div class="user-actions">
        <template v-if="!currentUser">
          <button class="btn-outline small" @click="router.push('/register')">注册</button>
          <button class="btn-primary small" @click="router.push('/login')">登录</button>
        </template>
        <template v-else>
          <router-link to="/write" class="action-link hide-mobile" title="写文章">写文章</router-link>
          <router-link to="/publish-video" class="action-link hide-mobile" title="发布视频">发布视频</router-link>
          <router-link to="/notifications" class="bell-link" title="通知" aria-label="通知">
            <span class="bell-icon">🔔</span>
            <span v-if="unreadCount > 0" class="bell-badge">{{ unreadCount > 99 ? '99+' : unreadCount }}</span>
          </router-link>
          <div class="user-menu" ref="menuRef">
            <button class="avatar-btn" aria-label="用户菜单" @click="menuOpen = !menuOpen">
              <UserAvatar :avatar="currentUser.avatar" :name="currentUser.nickname || currentUser.username" :size="38" />
            </button>
            <div v-if="menuOpen" class="user-dropdown">
              <div class="dropdown-head">
                <div class="dropdown-name">{{ currentUser.nickname || currentUser.username }}</div>
                <div class="dropdown-sub">@{{ currentUser.username }}</div>
              </div>
              <router-link :to="`/channel/${currentUser.id}`" class="dropdown-item" @click="menuOpen = false">我的频道</router-link>
              <router-link :to="`/profile/${currentUser.id}`" class="dropdown-item" @click="menuOpen = false">个人资料</router-link>
              <router-link to="/favorites" class="dropdown-item" @click="menuOpen = false">我的收藏</router-link>
              <router-link to="/write" class="dropdown-item" @click="menuOpen = false">写文章</router-link>
              <router-link to="/publish-video" class="dropdown-item" @click="menuOpen = false">发布视频</router-link>
              <router-link v-if="currentUser.role === 1" to="/admin/articles" class="dropdown-item" @click="menuOpen = false">管理后台</router-link>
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
import { darkMode, toggleDarkMode } from '../utils/theme.js'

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
  position: sticky; top: 0; z-index: 900;
  background: var(--v3-glass);
  backdrop-filter: blur(16px) saturate(1.4);
  -webkit-backdrop-filter: blur(16px) saturate(1.4);
  border-bottom: 1px solid var(--v3-line);
}
.header-content {
  max-width: var(--md-content-max); margin: 0 auto; padding: 10px 20px;
  display: flex; align-items: center; gap: 14px;
}
.logo { display: flex; align-items: center; gap: 10px; color: var(--v3-ink); text-decoration: none; white-space: nowrap; min-height: 44px; }
.logo-mark {
  width: 38px; height: 38px; border-radius: 12px; flex: none;
  background: var(--v3-accent); color: #111110;
  display: flex; align-items: center; justify-content: center;
  font-size: 19px; font-weight: 900;
}
.logo-text { font-size: 19px; font-weight: 900; letter-spacing: -0.02em; }
.logo-serif { font-size: 14px; color: var(--v3-muted); }
.nav {
  flex: 1; min-width: 0; display: flex; align-items: center; gap: 2px;
  overflow-x: auto; scrollbar-width: none; padding: 3px;
  background: color-mix(in srgb, var(--v3-card) 72%, transparent);
  border: 1px solid var(--v3-line); border-radius: 999px;
}
.nav::-webkit-scrollbar { display: none; }
.nav-item {
  flex: none; display: inline-flex; align-items: center; min-height: 38px;
  color: var(--v3-muted); text-decoration: none; font-size: 14px; font-weight: 600;
  padding: 7px 16px; border-radius: 999px; white-space: nowrap;
  transition: background-color var(--md-motion-fast), color var(--md-motion-fast), transform var(--md-motion-fast);
}
.nav-item:hover { color: var(--v3-ink); }
.nav-item:active { transform: scale(0.96); }
.nav-item.active { background: var(--v3-ink); color: var(--v3-bg); font-weight: 800; }
html.dark .nav-item.active { background: var(--v3-accent); color: #111110; }
.nav-category { font-size: 13px; padding: 7px 12px; }
.nav-divider { flex: none; width: 1px; height: 18px; background: var(--v3-line); margin: 0 4px; }
.icon-pill {
  flex: none; display: inline-flex; align-items: center; gap: 7px;
  min-height: 40px; padding: 8px 16px; border-radius: 999px;
  border: 1px solid var(--v3-line); background: var(--v3-card); color: var(--v3-ink);
  font-family: inherit; font-size: 13px; font-weight: 700; cursor: pointer;
  transition: border-color var(--md-motion-fast), transform var(--md-motion-fast);
}
.icon-pill:hover { border-color: var(--v3-ink); }
.icon-pill:active { transform: scale(0.96); }
.icon-pill kbd { font-family: var(--md-font-mono); font-size: 10px; letter-spacing: 0.06em; color: var(--v3-muted); border: 1px solid var(--v3-line); border-radius: 6px; padding: 1px 6px; }
.user-actions { flex: none; display: flex; align-items: center; gap: 8px; }
.action-link {
  color: var(--v3-ink); text-decoration: none; font-size: 14px; font-weight: 700;
  display: inline-flex; align-items: center; min-height: 40px; padding: 8px 14px;
  border-radius: 999px; white-space: nowrap;
}
.action-link:hover { background: var(--v3-accent-soft); }
.bell-link { position: relative; width: 40px; height: 40px; border-radius: 50%; display: flex; align-items: center; justify-content: center; text-decoration: none; }
.bell-link:hover { background: var(--md-state-hover-neutral); }
.bell-icon { font-size: 18px; }
.bell-badge {
  position: absolute; top: 3px; right: 1px; min-width: 18px; height: 18px; padding: 0 5px;
  border-radius: 999px; background: var(--md-error); color: #fff;
  font-size: 11px; font-weight: 800; display: flex; align-items: center; justify-content: center;
}
html.dark .bell-badge { color: #2a0a08; }
.user-menu { position: relative; }
.avatar-btn { border: none; background: transparent; cursor: pointer; padding: 0; border-radius: 50%; display: flex; align-items: center; justify-content: center; width: 44px; height: 44px; }
.avatar-btn:hover { background: var(--md-state-hover-neutral); }
.user-dropdown {
  position: absolute; top: calc(100% + 10px); right: 0; width: 214px;
  background: var(--v3-card); border: 1px solid var(--v3-line); border-radius: 20px;
  box-shadow: var(--md-shadow-3); padding: 8px; z-index: 950;
  animation: card-in var(--md-motion) var(--md-ease-out) both;
}
.dropdown-head { padding: 8px 12px 10px; border-bottom: 1px solid var(--v3-line); margin-bottom: 6px; }
.dropdown-name { font-weight: 800; color: var(--v3-ink); font-size: 15px; }
.dropdown-sub { font-size: 12px; color: var(--v3-muted); font-family: var(--md-font-mono); }
.dropdown-item {
  width: 100%; text-align: left; display: flex; align-items: center; min-height: 44px;
  padding: 9px 12px; border: none; background: transparent; border-radius: 12px;
  color: var(--v3-ink); text-decoration: none; font-size: 14px; font-weight: 600;
  cursor: pointer; font-family: inherit;
}
.dropdown-item:hover { background: var(--v3-soft); }
.dropdown-item.danger { color: var(--md-error); }
@media (max-width: 1180px) { .logo-serif, .view-switch-text { display: none; } }
@media (max-width: 900px) { .hide-mobile { display: none; } }
@media (max-width: 768px) {
  .header-content { padding: 8px 12px; gap: 8px; }
  .logo-text { display: none; }
  .palette-btn-text, .icon-pill kbd { display: none; }
  .icon-pill { padding: 8px 12px; }
  .nav-item { padding: 7px 12px; font-size: 13px; }
}
</style>
