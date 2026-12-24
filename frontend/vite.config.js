import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// v2.2.0 性能优化：把第三方依赖拆成独立 vendor chunk，
// 业务代码更新时浏览器可继续复用已缓存的 vendor；
// 路由页面已全部动态 import 懒加载（见 src/router/index.js）。
function manualChunks(id) {
  if (!id.includes('node_modules')) return undefined
  // Vue 核心 + 路由
  if (/node_modules\/(vue|vue-router|@vue)\//.test(id)) return 'vendor-vue'
  // ElementPlus 及其运行时依赖（@vueuse/@popperjs/lodash/dayjs 等只被它使用）
  if (
    /node_modules\/(element-plus|@element-plus|@vueuse|@popperjs|@ctrl|async-validator|lodash|lodash-es|lodash-unified|dayjs|memoize-one|normalize-wheel-es)\//.test(
      id
    )
  ) {
    return 'vendor-element-plus'
  }
  // axios 及其依赖
  if (
    /node_modules\/(axios|follow-redirects|form-data|proxy-from-env|combined-stream|delayed-stream|mime-db|mime-types|asynckit|es-set-tostringtag|agent-base|https-proxy-agent|debug|ms)\//.test(
      id
    )
  ) {
    return 'vendor-axios'
  }
  return 'vendor'
}

export default defineConfig({
  plugins: [vue()],
  build: {
    rollupOptions: {
      output: { manualChunks }
    },
    // ElementPlus 全量引入的 vendor chunk 本身接近 1MB，属预期体积；
    // 提高阈值避免每次构建刷警告，实际体积见构建报告。
    chunkSizeWarningLimit: 1024
  },
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true
      }
    }
  }
})
