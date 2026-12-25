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
    <component :is="footerComp" v-if="footerComp" />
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
    <!-- 命令面板（v2.7.0）：首次唤起才加载 chunk，不进首屏包 -->
    <component :is="paletteComp" v-if="paletteComp" :open="paletteOpen" @close="paletteOpen = false" />
    <div class="floating-actions">
      <button class="float-btn" :title="darkMode ? '切换浅色模式' : '切换暗色模式'" @click="toggleDarkMode">
        {{ darkMode ? '☀️' : '🌙' }}
      </button>
      <button v-show="showBackTop" class="float-btn" title="回到顶部" @click="backToTop">⬆️</button>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, shallowRef } from 'vue'
import { useRoute } from 'vue-router'
import Header from './components/Header.vue'
import { getCurrentUser } from './utils/index.ts'

const route = useRoute()

// 命令面板搜索（v2.7.0）：Ctrl/Cmd+K 或顶栏搜索按钮（自定义事件）唤起
// 手工动态 import 而非 defineAsyncComponent：避免 Vue 异步组件运行时进首屏 vendor
const paletteComp = shallowRef(null)
const footerComp = shallowRef(null)
const paletteOpen = ref(false)
const openPalette = async () => {
  if (!paletteComp.value) {
    paletteComp.value = (await import('./components/CommandPalette.vue')).default
  }
  paletteOpen.value = true
}
const onGlobalKeydown = (e) => {
  if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
    e.preventDefault()
    if (paletteOpen.value) paletteOpen.value = false
    else openPalette()
  }
}

// 带参数页面（分类/文章/视频/频道/个人页）参数变化时强制重挂载，
// 避免同组件复用导致点了新分类/新文章页面不更新、刷新才好。
// 无参数页面只按路由名，避免搜索 query 变化等场景无谓重挂载丢状态。
const PARAM_ROUTES = ['Category', 'ArticleDetail', 'VideoDetail', 'Channel', 'UserProfile']
const viewKey = computed(() =>
  PARAM_ROUTES.includes(route.name) ? `${route.name}:${route.params.id}` : String(route.name || route.path)
)

// 暗色模式：localStorage 持久化，html.dark 配合 Element Plus 暗色变量
const darkMode = ref(localStorage.getItem('campus-blog-theme') === 'dark')
let darkCssLoaded = false
const applyTheme = () => {
  document.documentElement.classList.toggle('dark', darkMode.value)
  if (darkMode.value && !darkCssLoaded) {
    darkCssLoaded = true
    import('./styles/dark-overrides.css')
  }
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
  // 页脚在首屏之外：闲时懒加载，不占首屏体积（v2.7.0）
  const loadFooter = async () => {
    footerComp.value = (await import('./components/Footer.vue')).default
  }
  if ('requestIdleCallback' in window) window.requestIdleCallback(loadFooter)
  else window.setTimeout(loadFooter, 300)
  window.addEventListener('scroll', onScroll, { passive: true })
  window.addEventListener('keydown', onGlobalKeydown)
  window.addEventListener('open-command-palette', openPalette)
  onScroll()
})
onUnmounted(() => {
  window.removeEventListener('scroll', onScroll)
  window.removeEventListener('keydown', onGlobalKeydown)
  window.removeEventListener('open-command-palette', openPalette)
})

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

</style>
