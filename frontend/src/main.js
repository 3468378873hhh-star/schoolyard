import { createApp } from 'vue'
import App from './App.vue'
import router from './router'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'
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

const app = createApp(App)

app.use(router)
// 中文语言包：分页 Total 等组件文案显示中文（v2.5.0）
app.use(ElementPlus, { locale: zhCn })
app.mount('#app')