<template>
  <!-- 移动端顶栏（v3.0.0）：刊物刊头 + 胶囊搜索 + 深浅切换 + 分类横滑 -->
  <header class="m-header">
    <div class="m-header-row">
      <router-link to="/" class="m-logo" aria-label="校园博客首页">
        <span class="m-logo-mark">校</span>
        <span class="m-logo-text">校园博客</span>
      </router-link>
      <button class="m-search" aria-label="搜索文章、视频、标签" @click="openPalette">
        <span aria-hidden="true">⌕</span>
        <span class="m-search-hint">搜文章 / 视频 / 标签</span>
      </button>
      <button class="m-icon-btn" :title="darkMode ? '切换浅色模式' : '切换深色模式'" :aria-label="darkMode ? '切换浅色模式' : '切换深色模式'" @click="toggleDarkMode">{{ darkMode ? '☀' : '☾' }}</button>
      <button class="m-icon-btn" title="切换到桌面版" aria-label="切换到桌面版" @click="toggleViewMode">▭</button>
    </div>
    <nav class="m-cats" aria-label="文章分类">
      <router-link to="/" class="m-cat" :class="{ active: route.path === '/' }">推荐</router-link>
      <router-link to="/videos" class="m-cat" :class="{ active: route.path.startsWith('/video') }">视频</router-link>
      <router-link to="/feed" class="m-cat" :class="{ active: route.path === '/feed' }">动态</router-link>
      <router-link
        v-for="category in categories"
        :key="category.id"
        :to="`/category/${category.id}`"
        class="m-cat"
        :class="{ active: route.path === `/category/${category.id}` }"
      >{{ category.name }}</router-link>
      <router-link to="/search" class="m-cat" :class="{ active: route.path === '/search' }">搜索中心</router-link>
    </nav>
  </header>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { getCategories } from '../api/category'
import { toggleViewMode } from '../utils/device.ts'
import { darkMode, toggleDarkMode } from '../utils/theme.js'

const route = useRoute()
const categories = ref([])

const openPalette = () => window.dispatchEvent(new CustomEvent('open-command-palette'))

onMounted(async () => {
  try {
    const res = await getCategories()
    if (res.success) categories.value = res.data || []
  } catch {
    // 分类加载失败时顶栏仍保留推荐/视频/搜索入口，不空白
  }
})
</script>

<style scoped>
.m-header {
  position: sticky; top: 0; z-index: 900;
  background: var(--v3-glass);
  backdrop-filter: blur(16px) saturate(1.4);
  -webkit-backdrop-filter: blur(16px) saturate(1.4);
  border-bottom: 1px solid var(--v3-line);
  padding-top: env(safe-area-inset-top);
}
.m-header-row { display: flex; align-items: center; gap: 8px; padding: 8px 12px 4px; }
.m-logo { flex: none; display: flex; align-items: center; gap: 7px; min-height: 44px; color: var(--v3-ink); font-size: 16px; font-weight: 900; letter-spacing: -0.02em; text-decoration: none; white-space: nowrap; }
.m-logo-mark { width: 34px; height: 34px; border-radius: 11px; background: var(--v3-accent); color: #111110; display: flex; align-items: center; justify-content: center; font-size: 17px; font-weight: 900; }
.m-search {
  flex: 1; min-width: 0; min-height: 44px; display: flex; align-items: center; gap: 8px;
  padding: 0 16px; border: 1px solid var(--v3-line); border-radius: 999px;
  background: var(--v3-card); color: var(--v3-muted);
  font-size: 14px; font-family: inherit; cursor: pointer; text-align: left;
}
.m-search:active { transform: scale(0.98); }
.m-search-hint { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.m-icon-btn {
  flex: none; width: 44px; height: 44px; border: 1px solid var(--v3-line); border-radius: 50%;
  background: var(--v3-card); color: var(--v3-ink);
  display: flex; align-items: center; justify-content: center;
  font-size: 18px; text-decoration: none; cursor: pointer; font-family: inherit;
}
.m-icon-btn:active { transform: scale(0.94); background: var(--v3-accent-soft); }
.m-cats { display: flex; gap: 6px; overflow-x: auto; scrollbar-width: none; padding: 4px 12px 10px; -webkit-overflow-scrolling: touch; }
.m-cats::-webkit-scrollbar { display: none; }
.m-cat {
  flex: none; display: inline-flex; align-items: center; min-height: 38px;
  padding: 7px 16px; border-radius: 999px; border: 1px solid var(--v3-line);
  background: var(--v3-card); color: var(--v3-muted);
  font-size: 14px; font-weight: 600; text-decoration: none; white-space: nowrap;
}
.m-cat.active { background: var(--v3-ink); border-color: var(--v3-ink); color: var(--v3-bg); font-weight: 800; }
html.dark .m-cat.active { background: var(--v3-accent); border-color: var(--v3-accent); color: #111110; }
</style>
