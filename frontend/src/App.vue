<template>
  <div class="app-container" :class="isMobileView ? 'is-mobile-view' : 'is-desktop-view'">
    <!-- 双端分离（v2.8.0）：桌面顶栏 / 移动顶栏分组件，按端懒加载，互不进对方首屏 -->
    <component :is="headerComp" v-if="headerComp" />
    <div v-else class="header-placeholder" aria-hidden="true"></div>
    <main class="main-content">
      <router-view v-slot="{ Component }">
        <transition name="page" mode="out-in">
          <component :is="Component" :key="viewKey" />
        </transition>
      </router-view>
    </main>
    <component :is="footerComp" v-if="footerComp" />
    <!-- 移动端底部导航：仅移动布局加载 -->
    <component :is="bottomNavComp" v-if="isMobileView && bottomNavComp" />
    <!-- 命令面板（v2.7.0）：首次唤起才加载 chunk，不进首屏包 -->
    <component :is="paletteComp" v-if="paletteComp" :open="paletteOpen" @close="paletteOpen = false" />
    <div class="floating-actions">
      <button
        class="float-btn"
        :title="isMobileView ? '切换到桌面版' : '切换到移动版'"
        :aria-label="isMobileView ? '切换到桌面版' : '切换到移动版'"
        @click="toggleViewMode"
      >
        {{ isMobileView ? '🖥️' : '📱' }}
      </button>
      <button class="float-btn" :title="darkMode ? '切换浅色模式' : '切换暗色模式'" @click="toggleDarkMode">
        {{ darkMode ? '☀️' : '🌙' }}
      </button>
      <button v-show="showBackTop" class="float-btn" title="回到顶部" @click="backToTop">⬆️</button>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, shallowRef, watch } from 'vue'
import { useRoute } from 'vue-router'
import { initDeviceView, isMobileView, toggleViewMode } from './utils/device.ts'

const route = useRoute()

// 命令面板搜索（v2.7.0）：Ctrl/Cmd+K 或顶栏搜索按钮（自定义事件）唤起
// 手工动态 import 而非 defineAsyncComponent：避免 Vue 异步组件运行时进首屏 vendor
const paletteComp = shallowRef(null)
const footerComp = shallowRef(null)
const headerComp = shallowRef(null)
const bottomNavComp = shallowRef(null)
// 按端加载布局组件：移动端不下载桌面顶栏，PC 不下载移动底栏
const loadLayout = async () => {
  if (isMobileView.value) {
    headerComp.value = (await import('./components/MobileHeader.vue')).default
    if (!bottomNavComp.value) {
      bottomNavComp.value = (await import('./components/MobileBottomNav.vue')).default
    }
  } else {
    headerComp.value = (await import('./components/Header.vue')).default
  }
}
watch(isMobileView, loadLayout)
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
  initDeviceView()
  loadLayout()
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

/* ============ 双端布局（v2.8.0） ============ */
.header-placeholder {
  height: 60px;
}
.is-mobile-view .header-placeholder { height: 104px; }
.is-mobile-view .main-content {
  padding: 14px 14px calc(96px + env(safe-area-inset-bottom));
}
.is-mobile-view .floating-actions {
  bottom: calc(92px + env(safe-area-inset-bottom));
  right: 14px;
}
.is-mobile-view .footer {
  margin-bottom: 64px;
}
/* PC 上强制移动版：内容收成手机宽居中呈现 */
@media (min-width: 769px) {
  .is-mobile-view {
    max-width: 520px;
    margin: 0 auto;
    border-left: 1px solid color-mix(in srgb, var(--md-outline-variant) 55%, transparent);
    border-right: 1px solid color-mix(in srgb, var(--md-outline-variant) 55%, transparent);
    box-shadow: var(--md-shadow-3);
  }
  .is-mobile-view .floating-actions {
    right: calc(50% - 246px);
  }
}
</style>
