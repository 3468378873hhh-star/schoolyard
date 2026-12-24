import { createApp } from 'vue'
import App from './App.vue'
import router from './router'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import 'element-plus/theme-chalk/dark/css-vars.css'
import { scheduleChunkReloadFallback } from './utils/chunk-reload'

// Vite 预加载 chunk 失败（多为部署后旧缓存引用已失效 chunk）：
// 不 preventDefault，让 router.onError 先带目标路径自愈；
// 若错误不经路由（如首屏预加载），延迟兜底硬刷新当前页一次。
window.addEventListener('vite:preloadError', () => {
  scheduleChunkReloadFallback()
})

const app = createApp(App)

app.use(router)
app.use(ElementPlus)
app.mount('#app')