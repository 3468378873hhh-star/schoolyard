<template>
  <div class="app-container">
    <Header />
    <main class="main-content">
      <router-view :key="viewKey" />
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
      <router-link :to="profilePath" class="bottom-nav-item" :class="{ active: isActive('/profile') || isActive('/channel') || isActive('/favorites') }">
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
/* ============ MD3 设计变量（浅紫色系） ============ */
:root {
  --md-primary: #6750a4;
  --md-on-primary: #ffffff;
  --md-primary-container: #eaddff;
  --md-on-primary-container: #21005d;
  --md-secondary: #625b71;
  --md-on-secondary: #ffffff;
  --md-secondary-container: #e8def8;
  --md-on-secondary-container: #1d192b;
  --md-tertiary: #7d5260;
  --md-tertiary-container: #ffd8e4;
  --md-on-tertiary-container: #31111d;
  --md-surface: #fef7ff;
  --md-surface-container-lowest: #ffffff;
  --md-surface-container-low: #f7f2fa;
  --md-surface-container: #f3edf7;
  --md-surface-container-high: #ece6f0;
  --md-surface-container-highest: #e6e0e9;
  --md-on-surface: #1d1b20;
  --md-on-surface-variant: #49454f;
  --md-outline: #79747e;
  --md-outline-variant: #cac4d0;
  --md-error: #b3261e;
  --md-radius-sm: 8px;
  --md-radius-md: 12px;
  --md-radius-lg: 16px;
  --md-radius-xl: 24px;
  /* Element Plus 主题对齐 */
  --el-color-primary: #6750a4;
  --el-color-primary-light-3: #8a76b8;
  --el-color-primary-light-5: #b3a4d1;
  --el-color-primary-light-7: #d3c9e8;
  --el-color-primary-light-8: #e2dbf2;
  --el-color-primary-light-9: #f1ecfa;
  --el-color-primary-dark-2: #524083;
  --el-border-radius-base: 12px;
}

html.dark {
  --md-primary: #d0bcff;
  --md-on-primary: #381e72;
  --md-primary-container: #4f378b;
  --md-on-primary-container: #eaddff;
  --md-secondary: #ccc2dc;
  --md-on-secondary: #332d41;
  --md-secondary-container: #4a4458;
  --md-on-secondary-container: #e8def8;
  --md-tertiary: #efb8c8;
  --md-tertiary-container: #633b48;
  --md-on-tertiary-container: #ffd8e4;
  --md-surface: #141218;
  --md-surface-container-lowest: #0f0d13;
  --md-surface-container-low: #1d1b20;
  --md-surface-container: #211f26;
  --md-surface-container-high: #2b2930;
  --md-surface-container-highest: #36343b;
  --md-on-surface: #e6e0e9;
  --md-on-surface-variant: #cac4d0;
  --md-outline: #938f99;
  --md-outline-variant: #49454f;
  --md-error: #f2b8b5;
  --el-color-primary: #d0bcff;
  --el-color-primary-light-3: #b79ced;
  --el-color-primary-light-5: #9a7fe0;
  --el-color-primary-light-7: #6f57a8;
  --el-color-primary-light-8: #54407f;
  --el-color-primary-light-9: #3a2c5c;
  --el-color-primary-dark-2: #eaddff;
}

* {
  margin: 0;
  padding: 0;
  box-sizing: border-box;
}

body {
  font-family: 'Microsoft YaHei', 'PingFang SC', -apple-system, sans-serif;
  background: var(--md-surface);
  color: var(--md-on-surface);
  transition: background-color 0.3s, color 0.3s;
}

a {
  color: var(--md-primary);
}

/* 移动端点击：去掉点击高亮与双击缩放干扰（manipulation 仍允许正常滚动） */
html {
  -webkit-tap-highlight-color: transparent;
}
a,
button,
.chip,
.tag-chip,
.article-card,
.video-card,
.feed-card,
.notification-item,
.bottom-nav-item {
  -webkit-tap-highlight-color: transparent;
  touch-action: manipulation;
}

/* ============ 通用 MD3 组件类 ============ */
.md-card {
  background: var(--md-surface-container-low);
  border-radius: var(--md-radius-xl);
  padding: 24px;
}

.page-title {
  font-size: 26px;
  font-weight: 700;
  color: var(--md-on-surface);
  margin-bottom: 6px;
}

.page-subtitle {
  color: var(--md-on-surface-variant);
  font-size: 14px;
  margin-bottom: 24px;
}

.section-heading {
  font-size: 20px;
  font-weight: 700;
  color: var(--md-on-surface);
  margin: 28px 0 16px;
  display: flex;
  align-items: center;
  gap: 10px;
}

.chip-row {
  display: flex;
  gap: 10px;
  overflow-x: auto;
  padding-bottom: 6px;
  scrollbar-width: none;
}
.chip-row::-webkit-scrollbar { display: none; }

.chip {
  flex: none;
  border: 1px solid var(--md-outline-variant);
  background: var(--md-surface-container-low);
  color: var(--md-on-surface-variant);
  font-size: 14px;
  padding: 8px 18px;
  border-radius: 999px;
  cursor: pointer;
  transition: all 0.2s;
  font-family: inherit;
}
.chip:hover {
  background: var(--md-surface-container-high);
  color: var(--md-on-surface);
}
.chip.active {
  background: var(--md-primary);
  border-color: var(--md-primary);
  color: var(--md-on-primary);
  font-weight: 600;
}

.btn-primary,
.btn-tonal,
.btn-outline {
  border: none;
  border-radius: 999px;
  font-size: 14px;
  font-weight: 600;
  padding: 10px 24px;
  cursor: pointer;
  transition: opacity 0.2s, background 0.2s;
  font-family: inherit;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  justify-content: center;
  text-decoration: none;
}
.btn-primary {
  background: var(--md-primary);
  color: var(--md-on-primary);
}
.btn-primary:hover:not(:disabled) { opacity: 0.88; }
.btn-primary:disabled { opacity: 0.45; cursor: not-allowed; }
.btn-tonal {
  background: var(--md-secondary-container);
  color: var(--md-on-secondary-container);
}
.btn-tonal:hover:not(:disabled) { opacity: 0.85; }
.btn-tonal:disabled { opacity: 0.45; cursor: not-allowed; }
.btn-outline {
  background: transparent;
  border: 1px solid var(--md-outline);
  color: var(--md-primary);
}
.btn-outline:hover:not(:disabled) { background: var(--md-primary-container); }
.btn-primary.small,
.btn-tonal.small,
.btn-outline.small {
  padding: 7px 16px;
  font-size: 13px;
}

.empty-tip {
  text-align: center;
  color: var(--md-on-surface-variant);
  padding: 48px 20px;
  font-size: 15px;
}

/* 空状态兜底：图标 + 说明 + 入口按钮（各列表页共用） */
.empty-state {
  text-align: center;
  padding: 56px 20px;
  color: var(--md-on-surface-variant);
}
.empty-state-icon {
  font-size: 44px;
  line-height: 1.2;
  margin-bottom: 14px;
}
.empty-state-title {
  font-size: 17px;
  font-weight: 700;
  color: var(--md-on-surface);
  margin-bottom: 8px;
}
.empty-state-text {
  font-size: 14px;
  line-height: 1.7;
  max-width: 420px;
  margin: 0 auto;
}
.empty-state-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  justify-content: center;
  margin-top: 22px;
}

.kw-mark {
  background: var(--md-tertiary-container);
  color: var(--md-on-tertiary-container);
  border-radius: 3px;
  padding: 0 2px;
}

.tag-chip {
  display: inline-block;
  background: var(--md-secondary-container);
  color: var(--md-on-secondary-container);
  font-size: 12px;
  padding: 4px 12px;
  border-radius: 999px;
  cursor: pointer;
  transition: opacity 0.2s;
}
.tag-chip:hover { opacity: 0.8; }

/* ============ 布局 ============ */
.app-container {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.main-content {
  flex: 1;
  padding: 28px 20px 40px;
  max-width: 1240px;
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
  width: 46px;
  height: 46px;
  border: none;
  border-radius: 16px;
  background: var(--md-surface-container-high);
  color: var(--md-on-surface);
  box-shadow: 0 4px 16px rgba(0, 0, 0, 0.16);
  font-size: 18px;
  cursor: pointer;
  transition: transform 0.2s;
  pointer-events: auto;
}
.float-btn:hover { transform: translateY(-2px); }

/* ============ 移动端底部导航 ============ */
.bottom-nav {
  display: none;
}

@media (max-width: 768px) {
  .main-content {
    padding: 18px 14px 96px;
  }
  .bottom-nav {
    display: flex;
    position: fixed;
    left: 0;
    right: 0;
    bottom: 0;
    z-index: 1000;
    background: var(--md-surface-container);
    border-top: 1px solid var(--md-outline-variant);
    padding: 6px 4px calc(6px + env(safe-area-inset-bottom));
  }
  .bottom-nav-item {
    flex: 1;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 2px;
    font-size: 11px;
    color: var(--md-on-surface-variant);
    text-decoration: none;
    padding: 4px 0;
    border-radius: 999px;
    min-height: 48px;
    justify-content: center;
  }
  .bottom-nav-icon {
    font-size: 19px;
    line-height: 1.2;
    padding: 2px 16px;
    border-radius: 999px;
  }
  .bottom-nav-item.active {
    color: var(--md-on-surface);
    font-weight: 700;
  }
  .bottom-nav-item.active .bottom-nav-icon {
    background: var(--md-secondary-container);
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
