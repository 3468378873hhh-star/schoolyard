import { createApp, h } from 'vue'
import App from './App.vue'
import router from './router'
// v2.6.0 Element Plus 按需加载：不再全量注册/全量 CSS。
// 模板 el-* 由 unplugin-vue-components 解析，ElMessage 等服务式组件由
// unplugin-auto-import 解析（见 vite.config.js），样式随组件按需注入。
// 仅保留：中文 locale（经 ElConfigProvider 全局生效，分页 Total 等文案中文）
// 与暗色 CSS 变量（体积小，html.dark 时供按需组件取色）。
import { ElConfigProvider } from 'element-plus/es/components/config-provider/index'
import 'element-plus/es/components/config-provider/style/css'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/theme-chalk/dark/css-vars.css'
// 设计系统（令牌/通用组件/骨架屏/动效）在 Element Plus 之后加载以覆盖其变量
import './styles/design-system.css'
import { scheduleChunkReloadFallback } from './utils/chunk-reload'

// Vite 预加载 chunk 失败（多为部署后旧缓存引用已失效 chunk）：
// 不 preventDefault，让 router.onError 先带目标路径自愈；
// 若错误不经路由（如首屏预加载），延迟兜底硬刷新当前页一次。
window.addEventListener('vite:preloadError', () => {
  scheduleChunkReloadFallback()
})

const app = createApp({
  render: () => h(ElConfigProvider, { locale: zhCn }, { default: () => h(App) })
})

// 滚动入场（v3.0.0）：v-reveal 元素进入视口时加 .is-in，stagger 由 --i 控制
app.directive('reveal', {
  mounted(el) {
    el.classList.add('reveal')
    if (!('IntersectionObserver' in window)) { el.classList.add('is-in'); return }
    const io = new IntersectionObserver((entries) => {
      for (const e of entries) {
        if (e.isIntersecting) { el.classList.add('is-in'); io.disconnect() }
      }
    }, { threshold: 0.08, rootMargin: '0px 0px -6% 0px' })
    io.observe(el)
    el._revealIo = io
  },
  unmounted(el) { el._revealIo?.disconnect() }
})

app.use(router)
app.mount('#app')
