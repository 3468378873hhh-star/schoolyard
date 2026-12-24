<template>
  <div class="app-container">
    <Header />
    <main class="main-content">
      <router-view v-slot="{ Component }">
        <transition name="page" mode="out-in">
          <component :is="Component" :key="viewKey" />
        </transition>
      </router-view>
    </main>
    <Footer />
    <!-- 移动端底部导航 -->
    <nav class="bottom-nav">
      <router-link to="/" class="bottom-nav-item" :class="{ active: isActive('/') }">
        <span class="bottom-nav-icon">🏠</span><span>首页</span>
      </router-link>
      <router-link to="/videos" class="bottom-nav-item" :class="{ active: isActive('/videos') || isActive('/video') }">
        <span class="bottom-nav-icon">▶️</span><span>视频</span>
      </router-link>
      <router-link to="/feed" class="bottom-nav-item" :class="{ active: isActive('/feed') }">
        <span class="bottom-nav-icon">📰</span><span>动态</span>
      </router-link>
      <router-link to="/notifications" class="bottom-nav-item" :class="{ active: isActive('/notifications') }">
        <span class="bottom-nav-icon">🔔</span><span>通知</span>
      </router-link>
      <router-link :to="profilePath" class="bottom-nav-item" :class="{ active: isActive('/profile') || isActive('/channel') || isActive('/favorites') || isActive('/login') || isActive('/register') }">
        <span class="bottom-nav-icon">👤</span><span>我的</span>
      </router-link>
    </nav>
    <div class="floating-actions">
      <button class="float-btn" :title="darkMode ? '切换浅色模式' : '切换暗色模式'" @click="toggleDarkMode">
        {{ darkMode ? '☀️' : '🌙' }}
      </button>
      <button v-show="showBackTop" class="float-btn" title="回到顶部" @click="backToTop">⬆️</button>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import Header from './components/Header.vue'
import Footer from './components/Footer.vue'
import { getCurrentUser } from './utils'

const route = useRoute()

// 带参数页面（分类/文章/视频/频道/个人页）参数变化时强制重挂载，
// 避免同组件复用导致点了新分类/新文章页面不更新、刷新才好。
// 无参数页面只按路由名，避免搜索 query 变化等场景无谓重挂载丢状态。
const PARAM_ROUTES = ['Category', 'ArticleDetail', 'VideoDetail', 'Channel', 'UserProfile']
const viewKey = computed(() =>
  PARAM_ROUTES.includes(route.name) ? `${route.name}:${route.params.id}` : String(route.name || route.path)
)

// 暗色模式：localStorage 持久化，html.dark 配合 Element Plus 暗色变量
const darkMode = ref(localStorage.getItem('campus-blog-theme') === 'dark')
const applyTheme = () => {
  document.documentElement.classList.toggle('dark', darkMode.value)
}
const toggleDarkMode = () => {
  darkMode.value = !darkMode.value
  localStorage.setItem('campus-blog-theme', darkMode.value ? 'dark' : 'light')
  applyTheme()
}

// 回到顶部
const showBackTop = ref(false)
const onScroll = () => { showBackTop.value = window.scrollY > 400 }
const backToTop = () => window.scrollTo({ top: 0, behavior: 'smooth' })

onMounted(() => {
  applyTheme()
  window.addEventListener('scroll', onScroll, { passive: true })
  onScroll()
})
onUnmounted(() => window.removeEventListener('scroll', onScroll))

const isActive = (prefix) => prefix === '/' ? route.path === '/' : route.path.startsWith(prefix)
const profilePath = computed(() => {
  const user = getCurrentUser()
  return user ? `/channel/${user.id}` : '/login'
})
</script>

<style>
/* 设计令牌与通用组件类见 src/styles/design-system.css（v2.5.0 统一） */

/* ============ 布局 ============ */
.app-container {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.main-content {
  flex: 1;
  padding: var(--md-space-6) 20px var(--md-space-7);
  max-width: var(--md-content-max);
  margin: 0 auto;
  width: 100%;
}

.floating-actions {
  position: fixed;
  right: 24px;
  bottom: 24px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  z-index: 999;
  /* 容器本身（含按钮间隙）不拦截内容区点击，只有按钮可点 */
  pointer-events: none;
}

.float-btn {
  width: var(--md-touch);
  height: var(--md-touch);
  border: 1px solid color-mix(in srgb, var(--md-outline-variant) 60%, transparent);
  border-radius: var(--md-radius-lg);
  background: var(--md-glass-strong);
  backdrop-filter: blur(14px) saturate(1.4);
  -webkit-backdrop-filter: blur(14px) saturate(1.4);
  color: var(--md-on-surface);
  box-shadow: var(--md-shadow-2);
  font-size: 18px;
  cursor: pointer;
  transition: transform var(--md-motion-fast), box-shadow var(--md-motion-fast);
  pointer-events: auto;
}
.float-btn:hover { transform: translateY(-2px); box-shadow: var(--md-shadow-3); }
.float-btn:active { transform: scale(0.94); }

/* ============ 移动端底部导航 ============ */
.bottom-nav {
  display: none;
}

@media (max-width: 768px) {
  .main-content {
    padding: 18px 14px calc(96px + env(safe-area-inset-bottom));
  }
  .bottom-nav {
    display: flex;
    position: fixed;
    left: 0;
    right: 0;
    bottom: 0;
    z-index: 1000;
    background: var(--md-glass);
    backdrop-filter: blur(18px) saturate(1.5);
    -webkit-backdrop-filter: blur(18px) saturate(1.5);
    border-top: 1px solid color-mix(in srgb, var(--md-outline-variant) 65%, transparent);
    box-shadow: 0 -6px 24px rgba(33, 0, 93, 0.08);
    padding: 6px 4px calc(6px + env(safe-area-inset-bottom));
  }
  .bottom-nav-item {
    flex: 1;
    min-width: 0;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 2px;
    font-size: 11px;
    color: var(--md-on-surface-variant);
    text-decoration: none;
    padding: 4px 0;
    border-radius: var(--md-radius-full);
    min-height: var(--md-touch);
    transition: color var(--md-motion-fast);
    justify-content: center;
  }
  .bottom-nav-icon {
    font-size: 19px;
    line-height: 1.2;
    padding: 3px 18px;
    border-radius: var(--md-radius-full);
    transition: background-color var(--md-motion-fast), transform var(--md-motion-fast);
  }
  .bottom-nav-item:active .bottom-nav-icon { transform: scale(0.92); }
  .bottom-nav-item.active {
    color: var(--md-on-surface);
    font-weight: 700;
  }
  .bottom-nav-item.active .bottom-nav-icon {
    background: var(--md-secondary-container);
    box-shadow: var(--md-shadow-1);
  }
  .floating-actions {
    bottom: 92px;
    right: 14px;
  }
  .footer {
    margin-bottom: 64px;
  }
}

/* ============ 旧页面深色适配（Category/UserProfile/Login/Register/admin） ============ */
html.dark .article-card,
html.dark .sidebar-section,
html.dark .article-content,
html.dark .comments-section,
html.dark .login-container,
html.dark .register-container,
html.dark .profile-card,
html.dark .profile-section,
html.dark .admin-card,
html.dark .form-container {
  background: var(--md-surface-container-low) !important;
  box-shadow: none;
}

html.dark .article-title,
html.dark .hot-title,
html.dark .article-body,
html.dark .comment-content,
html.dark .category-list li a,
html.dark .category-title,
html.dark .login-title,
html.dark .register-title,
html.dark .username {
  color: var(--md-on-surface) !important;
}

html.dark .article-summary,
html.dark .sidebar-section h3,
html.dark .article-meta,
html.dark .comment-meta {
  color: var(--md-on-surface-variant) !important;
}

html.dark .category {
  background: var(--md-surface-container-high) !important;
  color: var(--md-on-surface) !important;
}

html.dark .search-input,
html.dark .comment-input,
html.dark .form-input,
html.dark .form-textarea,
html.dark .form-select {
  background: var(--md-surface-container-low);
  color: var(--md-on-surface);
  border-color: var(--md-outline-variant);
}

html.dark .hot-list li {
  border-bottom-color: var(--md-outline-variant);
}
html.dark .hot-rank {
  background: var(--md-surface-container-high);
  color: var(--md-on-surface-variant);
}
</style>
