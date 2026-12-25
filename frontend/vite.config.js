import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import AutoImport from 'unplugin-auto-import/vite'
import Components from 'unplugin-vue-components/vite'
import { ElementPlusResolver } from 'unplugin-vue-components/resolvers'

// v2.6.0 Element Plus 按需加载：
// - Components + ElementPlusResolver：模板里的 el-* 自动深导入组件与样式
// - AutoImport + ElementPlusResolver：ElMessage/ElMessageBox 等服务式 API 自动深导入与样式
// 生成的 src/components.d.ts / src/auto-imports.d.ts 纳入源码，供类型检查使用。
// 路由页面已全部动态 import 懒加载（admin/WriteArticle/VideoDetail 等，见 src/router/index.js）。

// v2.2.0 性能优化：把第三方依赖拆成独立 vendor chunk，
// 业务代码更新时浏览器可继续复用已缓存的 vendor。
function manualChunks(id) {
  if (!id.includes('node_modules')) return undefined
  // Vue 核心 + 路由
  if (/node_modules\/(vue|vue-router|@vue)\//.test(id)) return 'vendor-vue'
  // v2.6.0：ElementPlus 不再手工并入单一 vendor chunk——否则 admin 表格等
  // 懒加载路由用到的组件会被合并进首屏预加载文件，按需加载失效。
  // 交给 Rollup 按路由自然分包：首屏只带 ElMessage/ElConfigProvider 等实际用到的部分。
  // axios 及其依赖
  if (
    /node_modules\/(axios|follow-redirects|form-data|proxy-from-env|combined-stream|delayed-stream|mime-db|mime-types|asynckit|es-set-tostringtag|agent-base|https-proxy-agent|debug|ms)\//.test(
      id
    )
  ) {
    return 'vendor-axios'
  }
  // 其余依赖（含按需的 ElementPlus 组件）不手工合并，交 Rollup 按路由分包
  return undefined
}

export default defineConfig({
  plugins: [
    vue(),
    AutoImport({
      resolvers: [ElementPlusResolver()],
      dts: 'src/auto-imports.d.ts'
    }),
    Components({
      resolvers: [ElementPlusResolver()],
      dts: 'src/components.d.ts'
    })
  ],
  build: {
    rollupOptions: {
      output: { manualChunks }
    },
    chunkSizeWarningLimit: 1024
  },
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      // 上传文件本地 dev 同源代理到后端（v2.7.0）
      '/uploads': {
        target: 'http://localhost:8080',
        changeOrigin: true
      }
    }
  }
})
