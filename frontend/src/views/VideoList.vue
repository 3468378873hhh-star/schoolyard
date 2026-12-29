<template>
  <div class="video-list-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">📺 校园视频</h1>
        <p class="page-subtitle">活动现场、课堂分享、社团日常，都在这里</p>
      </div>
      <button class="btn-primary" @click="goPublish">🎬 发布视频</button>
    </div>

    <div class="filter-bar">
      <div class="chip-row category-chips">
        <button class="chip" :class="{ active: activeCategory === null }" @click="selectCategory(null)">全部</button>
        <button
          v-for="category in categories"
          :key="category.id"
          class="chip"
          :class="{ active: activeCategory === category.id }"
          @click="selectCategory(category.id)"
        >
          {{ category.name }}
        </button>
      </div>
      <div class="chip-row sort-chips">
        <button
          v-for="option in sortOptions"
          :key="option.value"
          class="chip"
          :class="{ active: sort === option.value }"
          @click="selectSort(option.value)"
        >
          {{ option.label }}
        </button>
      </div>
    </div>

    <!-- Shorts 横滑区 -->
    <section v-if="shorts.length" class="shorts-section">
      <h2 class="section-heading"><span class="shorts-logo">⚡</span> Shorts 短视频</h2>
      <div class="shorts-row">
        <VideoCard v-for="video in shorts" :key="video.id" :video="video" short class="short-card" />
      </div>
    </section>

    <section>
      <h2 class="section-heading">{{ activeCategoryName }}视频</h2>
      <div v-if="loading" class="skeleton-grid" aria-label="视频加载中">
        <div v-for="n in 6" :key="n" class="skeleton-video">
          <div class="skeleton-cover"></div>
          <div class="skeleton-lines">
            <div class="skeleton-line title"></div>
            <div class="skeleton-line short"></div>
          </div>
        </div>
      </div>
      <div v-else-if="!videos.length" class="empty-state">
        <div class="empty-state-icon">🎬</div>
        <div class="empty-state-title">暂无视频</div>
        <p class="empty-state-text">{{ activeCategory !== null ? '这个分类还没有视频，来发布第一个吧。' : '还没有人发布视频，来发布第一个吧。' }}</p>
        <div class="empty-state-actions">
          <button class="btn-primary" @click="goPublish">🎬 发布视频</button>
          <button v-if="activeCategory !== null" class="btn-tonal" @click="selectCategory(null)">查看全部视频</button>
          <router-link v-else to="/" class="btn-tonal">回首页看看</router-link>
        </div>
      </div>
      <div v-else class="video-grid">
        <VideoCard v-for="video in videos" :key="video.id" :video="video" />
      </div>
      <el-pagination
        v-if="total > pageSize"
        class="list-pagination"
        background
        layout="prev, pager, next, total"
        :total="total"
        :page-size="pageSize"
        :current-page="currentPage"
        @current-change="handlePageChange"
      />
    </section>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
// ElMessage/ElMessageBox 由 unplugin-auto-import + ElementPlusResolver 按需注入（v2.6.0）
import VideoCard from '../components/VideoCard.vue'
import { getCategories } from '../api/category'
import { getVideoList } from '../api/social'
import { getCurrentUser } from '../utils'

const router = useRouter()
const categories = ref([])
const videos = ref([])
const shorts = ref([])
const loading = ref(false)
const activeCategory = ref(null)
const sort = ref('latest')
const currentPage = ref(1)
const pageSize = ref(12)
const total = ref(0)

const sortOptions = [
  { value: 'latest', label: '最新发布' },
  { value: 'hot', label: '播放最多' },
  { value: 'likes', label: '点赞最多' }
]

const activeCategoryName = computed(() => {
  const found = categories.value.find((c) => c.id === activeCategory.value)
  return found ? found.name : '全部'
})

onMounted(() => {
  loadCategories()
  loadVideos()
  loadShorts()
})

const loadCategories = async () => {
  try {
    const res = await getCategories()
    if (res.success) categories.value = res.data || []
  } catch (err) {
    console.error('加载分类失败:', err)
  }
}

const loadVideos = async () => {
  loading.value = true
  try {
    const user = getCurrentUser()
    const params = { sort: sort.value, page: currentPage.value, size: pageSize.value }
    if (activeCategory.value != null) params.categoryId = activeCategory.value
    if (user) params.userId = user.id
    const res = await getVideoList(params)
    if (res.success) {
      videos.value = res.data || []
      total.value = res.total ?? videos.value.length
    } else {
      videos.value = []
    }
  } catch (err) {
    console.error('加载视频失败:', err)
    videos.value = []
  } finally {
    loading.value = false
  }
}

const loadShorts = async () => {
  try {
    const res = await getVideoList({ shortOnly: true, sort: 'hot', page: 1, size: 12 })
    if (res.success) shorts.value = res.data || []
  } catch (err) {
    console.error('加载短视频失败:', err)
  }
}

const selectCategory = (id) => {
  activeCategory.value = id
  currentPage.value = 1
  loadVideos()
}

const selectSort = (value) => {
  sort.value = value
  currentPage.value = 1
  loadVideos()
}

const handlePageChange = (page) => {
  currentPage.value = page
  loadVideos()
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

const goPublish = () => {
  if (!getCurrentUser()) {
    ElMessage.warning('请先登录后再发布视频')
    router.push('/login')
    return
  }
  router.push('/publish-video')
}
</script>

<style scoped>
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}
.filter-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 12px 28px;
  align-items: center;
  margin-bottom: 8px;
}
.category-chips {
  flex: 1;
  min-width: 240px;
}
.shorts-logo {
  color: var(--v3-accent);
}
.shorts-row {
  display: flex;
  gap: 14px;
  overflow-x: auto;
  padding: 4px 2px 14px;
  scroll-snap-type: x proximity;
  scrollbar-width: none;
}
.shorts-row::-webkit-scrollbar { display: none; }
.short-card {
  flex: none;
  width: 168px;
  scroll-snap-align: start;
}
.video-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 22px;
}
.list-pagination {
  margin-top: 28px;
  justify-content: center;
}
@media (max-width: 640px) {
  .video-grid {
    grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
    gap: 14px;
  }
  .short-card {
    width: 132px;
  }
}

/* v3.0.0 */ .shorts-logo { color: var(--v3-ink); background: var(--v3-accent); border-radius: 999px; padding: 2px 10px; }

</style>
