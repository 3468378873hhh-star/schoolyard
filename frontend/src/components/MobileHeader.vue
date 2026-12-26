<template>
  <!-- 移动端顶栏（v2.8.0 双端分离）：精简搜索 + 分类横滑，与桌面 Header 分开维护 -->
  <header class="m-header">
    <div class="m-header-row">
      <router-link to="/" class="m-logo" aria-label="校园博客首页">
        <span class="m-logo-mark">🎓</span>
        <span class="m-logo-text">校园博客</span>
      </router-link>
      <button class="m-search" aria-label="搜索文章、视频、标签" @click="openPalette">
        <span aria-hidden="true">🔍</span>
        <span class="m-search-hint">搜文章 / 视频 / 标签</span>
      </button>
      <router-link to="/feed" class="m-icon-btn" :class="{ active: route.path === '/feed' }" aria-label="动态">📰</router-link>
      <button class="m-icon-btn" title="切换到桌面版" aria-label="切换到桌面版" @click="toggleViewMode">🖥️</button>
    </div>
    <nav class="m-cats" aria-label="文章分类">
      <router-link to="/" class="m-cat" :class="{ active: route.path === '/' }">推荐</router-link>
      <router-link to="/videos" class="m-cat" :class="{ active: route.path.startsWith('/video') }">视频</router-link>
      <router-link
        v-for="category in categories"
        :key="category.id"
        :to="`/category/${category.id}`"
        class="m-cat"
        :class="{ active: route.path === `/category/${category.id}` }"
      >
        {{ category.name }}
      </router-link>
      <router-link to="/search" class="m-cat" :class="{ active: route.path === '/search' }">搜索中心</router-link>
    </nav>
  </header>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { getCategories } from '../api/category'
import { toggleViewMode } from '../utils/device.ts'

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
  position: sticky;
  top: 0;
  z-index: 900;
  background: var(--md-glass);
  backdrop-filter: blur(18px) saturate(1.5);
  -webkit-backdrop-filter: blur(18px) saturate(1.5);
  border-bottom: 1px solid color-mix(in srgb, var(--md-outline-variant) 65%, transparent);
  padding-top: env(safe-area-inset-top);
}
.m-header-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px 4px;
}
.m-logo {
  flex: none;
  display: flex;
  align-items: center;
  gap: 6px;
  min-height: 44px;
  color: var(--md-on-surface);
  font-size: 16px;
  font-weight: 800;
  text-decoration: none;
  white-space: nowrap;
}
.m-logo-mark {
  width: 36px;
  height: 36px;
  border-radius: var(--md-radius-md);
  background: linear-gradient(140deg, var(--md-primary-container), var(--md-tertiary-container));
  box-shadow: var(--md-shadow-1);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 17px;
}
.m-search {
  flex: 1;
  min-width: 0;
  min-height: 44px;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0 14px;
  border: 1px solid color-mix(in srgb, var(--md-outline-variant) 70%, transparent);
  border-radius: var(--md-radius-full);
  background: var(--md-surface-container-lowest);
  color: var(--md-on-surface-variant);
  font-size: 14px;
  font-family: inherit;
  cursor: pointer;
  text-align: left;
}
.m-search:active { transform: scale(0.98); }
.m-search-hint {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.m-icon-btn {
  flex: none;
  width: 44px;
  height: 44px;
  border: none;
  border-radius: 50%;
  background: transparent;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
  text-decoration: none;
  cursor: pointer;
}
.m-icon-btn:active { background: var(--md-state-press); }
.m-icon-btn.active { background: var(--md-secondary-container); }
.m-cats {
  display: flex;
  gap: 4px;
  overflow-x: auto;
  scrollbar-width: none;
  padding: 2px 12px 8px;
  -webkit-overflow-scrolling: touch;
}
.m-cats::-webkit-scrollbar { display: none; }
.m-cat {
  flex: none;
  display: inline-flex;
  align-items: center;
  min-height: 36px;
  padding: 6px 14px;
  border-radius: var(--md-radius-full);
  color: var(--md-on-surface-variant);
  font-size: 14px;
  text-decoration: none;
  white-space: nowrap;
}
.m-cat:active { background: var(--md-state-press); }
.m-cat.active {
  background: var(--md-secondary-container);
  color: var(--md-on-secondary-container);
  font-weight: 700;
}
</style>
