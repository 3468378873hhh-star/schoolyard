<template>
  <div class="app-container">
    <Header />
    <!-- 轮播图 - 仅在首页显示，通过路由判断 -->
    <Carousel 
      v-if="isHomePage" 
      :slides="carouselSlides" 
    />
    <main class="main-content">
      <router-view />
    </main>
    <Footer />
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
import Carousel from './components/Carousel.vue'

const route = useRoute()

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

// 通过路由判断是否为首页
const isHomePage = computed(() => {
  return route.path === '/'
})

// 轮播图数据 - 仅在首页时加载
const carouselSlides = ref([
  {
    image: 'https://picsum.photos/1200/450?random=10',
    title: '欢迎来到校园博客',
    description: '记录校园生活，分享成长点滴'
  },
  {
    image: 'https://picsum.photos/1200/450?random=20',
    title: '精彩校园活动',
    description: '丰富多彩的校园活动，等你来参与'
  },
  {
    image: 'https://picsum.photos/1200/450?random=30',
    title: '技术交流社区',
    description: '分享编程经验，探讨技术前沿'
  },
  {
    image: 'https://picsum.photos/1200/450?random=40',
    title: '学习交流平台',
    description: '互相学习，共同进步'
  }
])
</script>

<style>
* {
  margin: 0;
  padding: 0;
  box-sizing: border-box;
}

body {
  font-family: 'Microsoft YaHei', 'PingFang SC', sans-serif;
  transition: background-color 0.3s, color 0.3s;
}

.floating-actions {
  position: fixed;
  right: 24px;
  bottom: 24px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  z-index: 999;
}

.float-btn {
  width: 44px;
  height: 44px;
  border: none;
  border-radius: 50%;
  background: #fff;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.15);
  font-size: 18px;
  cursor: pointer;
  transition: transform 0.2s;
}

.float-btn:hover {
  transform: translateY(-2px);
}

/* 暗色模式：覆盖各页面写死的浅色卡片/文字 */
html.dark body {
  background-color: #141414;
  color: #e5eaf3;
}

html.dark .article-card,
html.dark .sidebar-section,
html.dark .article-content,
html.dark .comments-section,
html.dark .float-btn {
  background: #1d1e1f !important;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.4);
}

html.dark .article-title,
html.dark .hot-title,
html.dark .article-body,
html.dark .comment-content,
html.dark .category-list li a {
  color: #e5eaf3 !important;
}

html.dark .article-summary,
html.dark .sidebar-section h3 {
  color: #a3a6ad !important;
}

html.dark .category {
  background: #2a2a2b !important;
}

html.dark .search-input,
html.dark .comment-input {
  background: #1d1e1f;
  color: #e5eaf3;
  border-color: #4c4d4f;
}

.app-container {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.app-container > .carousel-container {
  max-width: 100%;
  margin: 0;
}

.main-content {
  flex: 1;
  padding: 30px 20px;
  max-width: 1200px;
  margin: 0 auto;
  width: 100%;
}
</style>