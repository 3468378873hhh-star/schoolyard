<template>
  <div class="search-page">
    <h1 class="page-title">🔍 搜索中心</h1>
    <p class="page-subtitle">一站搜索校园文章与视频</p>

    <SearchBox v-model="keyword" class="search-box" @search="handleSearch" />

    <div v-if="hotSearches.length" class="hot-row">
      <span class="hot-label">🔥 热门搜索</span>
      <button
        v-for="item in hotSearches"
        :key="item.keyword"
        class="chip hot-chip"
        @click="pickHot(item.keyword)"
      >
        {{ item.keyword }}<span v-if="item.count" class="hot-count">{{ formatCount(item.count) }}</span>
      </button>
    </div>

    <div class="filter-panel md-card">
      <div class="filter-group">
        <span class="filter-label">类型</span>
        <div class="chip-row">
          <button
            v-for="option in typeOptions"
            :key="option.value"
            class="chip"
            :class="{ active: type === option.value }"
            @click="selectType(option.value)"
          >
            {{ option.label }}
          </button>
        </div>
      </div>
      <div class="filter-group">
        <span class="filter-label">分类</span>
        <div class="chip-row">
          <button class="chip" :class="{ active: categoryId === null }" @click="selectCategory(null)">全部</button>
          <span v-if="filtersLoading && !categories.length" class="filter-loading">分类加载中…</span>
          <button
            v-for="category in categories"
            :key="category.id"
            class="chip"
            :class="{ active: categoryId === category.id }"
            @click="selectCategory(category.id)"
          >
            {{ category.name }}
          </button>
        </div>
      </div>
      <div v-if="tags.length" class="filter-group">
        <span class="filter-label">标签</span>
        <div class="chip-row">
          <button class="chip" :class="{ active: tagId === null }" @click="selectTag(null)">全部</button>
          <button
            v-for="tag in tags"
            :key="tag.id"
            class="chip"
            :class="{ active: tagId === tag.id }"
            @click="selectTag(tag.id)"
          >
            {{ tag.name }}
          </button>
        </div>
      </div>
      <div class="filter-group">
        <span class="filter-label">排序</span>
        <div class="chip-row">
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
    </div>

    <div v-if="loading" class="skeleton-list" aria-label="搜索中">
      <div v-for="n in 3" :key="n" class="skeleton-card">
        <div class="skeleton-cover"></div>
        <div class="skeleton-lines">
          <div class="skeleton-line title"></div>
          <div class="skeleton-line short"></div>
        </div>
      </div>
    </div>
    <template v-else-if="searched">
      <p class="result-count">
        共找到 <strong>{{ total }}</strong> 条结果
        <span v-if="keyword.trim()">（关键词「{{ keyword.trim() }}」）</span>
      </p>

      <section v-if="type !== 'video' && articles.length">
        <h2 class="section-heading">📝 文章（{{ articleTotal }}）</h2>
        <div class="article-list">
          <ArticleCard
            v-for="article in articles"
            :key="article.id"
            :article="article"
            :category-name="getCategoryName(article.categoryId)"
            :keyword="keyword"
          />
        </div>
      </section>

      <section v-if="type !== 'article' && videos.length">
        <h2 class="section-heading">🎬 视频（{{ videoTotal }}）</h2>
        <div class="video-grid">
          <VideoCard v-for="video in videos" :key="video.id" :video="video" :keyword="keyword" />
        </div>
      </section>

      <div v-if="!articles.length && !videos.length" class="empty-state">
        <div class="empty-state-icon">🔍</div>
        <div class="empty-state-title">没有找到相关内容</div>
        <p class="empty-state-text">换个关键词、减少筛选条件，或试试下面的热门搜索。</p>
        <div v-if="hotSearches.length" class="empty-state-actions">
          <button
            v-for="item in hotSearches.slice(0, 6)"
            :key="item.keyword"
            class="chip"
            @click="pickHot(item.keyword)"
          >
            🔥 {{ item.keyword }}
          </button>
        </div>
        <div v-else class="empty-state-actions">
          <router-link to="/" class="btn-primary">回首页看看</router-link>
        </div>
      </div>
    </template>
    <div v-else class="empty-state">
      <div class="empty-state-icon">🧭</div>
      <div class="empty-state-title">输入关键词开始探索</div>
      <p class="empty-state-text">一站搜索校园文章与视频，或直接点一个热门搜索。</p>
      <div v-if="hotSearches.length" class="empty-state-actions">
        <button
          v-for="item in hotSearches.slice(0, 6)"
          :key="item.keyword"
          class="chip"
          @click="pickHot(item.keyword)"
        >
          🔥 {{ item.keyword }}
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import SearchBox from '../components/SearchBox.vue'
import ArticleCard from '../components/ArticleCard.vue'
import VideoCard from '../components/VideoCard.vue'
import { searchAll, getHotSearches, getTagCloud } from '../api/social'
import { getCategories } from '../api/category'
import { getAllTags } from '../api/tag'
import { formatCount } from '../utils'

const route = useRoute()
const router = useRouter()

const keyword = ref(route.query.keyword || '')
const type = ref(['all', 'article', 'video'].includes(route.query.type) ? route.query.type : 'all')
const categoryId = ref(route.query.categoryId ? Number(route.query.categoryId) : null)
const tagId = ref(route.query.tagId ? Number(route.query.tagId) : null)
const sort = ref('relevance')

const categories = ref([])
const tags = ref([])
const DEFAULT_HOT = ['校园', 'Vue', 'Java', '学习', '视频'].map((keyword) => ({ keyword, count: 0 }))
const hotSearches = ref([...DEFAULT_HOT])
const articles = ref([])
const videos = ref([])
const total = ref(0)
const articleTotal = ref(0)
const videoTotal = ref(0)
const filtersLoading = ref(true)
const loading = ref(false)
const searched = ref(false)

const typeOptions = [
  { value: 'all', label: '全部' },
  { value: 'article', label: '文章' },
  { value: 'video', label: '视频' }
]
const sortOptions = [
  { value: 'relevance', label: '相关度' },
  { value: 'latest', label: '最新' },
  { value: 'hot', label: '最热' },
  { value: 'likes', label: '点赞最多' }
]

const getCategoryName = (id) => categories.value.find((c) => c.id === id)?.name || ''

const doSearch = async () => {
  loading.value = true
  try {
    const params = { type: type.value, sort: sort.value }
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    if (categoryId.value != null) params.categoryId = categoryId.value
    if (tagId.value != null) params.tagId = tagId.value
    const res = await searchAll(params)
    if (res.success && res.data) {
      articles.value = res.data.articles || []
      videos.value = res.data.videos || []
      // 分组总数与总计同源（v2.5.0 修差 1：此前分组标题用分页切片长度）
      articleTotal.value = res.data.articleTotal ?? articles.value.length
      videoTotal.value = res.data.videoTotal ?? videos.value.length
      total.value = res.data.total ?? articleTotal.value + videoTotal.value
    } else {
      articles.value = []
      videos.value = []
      total.value = 0
      articleTotal.value = 0
      videoTotal.value = 0
    }
    searched.value = true
  } catch (err) {
    console.error('搜索失败:', err)
    articles.value = []
    videos.value = []
    searched.value = true
  } finally {
    loading.value = false
  }
}

const syncQuery = () => {
  const query = {}
  if (keyword.value.trim()) query.keyword = keyword.value.trim()
  if (type.value !== 'all') query.type = type.value
  if (categoryId.value != null) query.categoryId = categoryId.value
  if (tagId.value != null) query.tagId = tagId.value
  router.replace({ path: '/search', query })
}

const handleSearch = (value) => {
  keyword.value = value
  syncQuery()
  doSearch()
}

const pickHot = (value) => {
  keyword.value = value
  syncQuery()
  doSearch()
}

const selectType = (value) => { type.value = value; syncQuery(); doSearch() }
const selectCategory = (id) => { categoryId.value = id; syncQuery(); doSearch() }
const selectTag = (id) => { tagId.value = id; syncQuery(); doSearch() }
const selectSort = (value) => { sort.value = value; doSearch() }

const loadFilters = async () => {
  filtersLoading.value = true
  // 分类与标签并行加载，分类选项尽快出现（此前串行等待标签云）
  const categoriesTask = (async () => {
    try {
      const res = await getCategories()
      if (res.success) categories.value = res.data || []
    } catch (err) {
      console.error('加载分类失败:', err)
    }
  })()
  // 标签优先用标签云（含热度），失败时回退到标签列表
  try {
    const res = await getTagCloud()
    if (res.success && Array.isArray(res.data) && res.data.length) {
      tags.value = res.data
      return
    }
    throw new Error('tag cloud empty')
  } catch {
    try {
      const res = await getAllTags()
      if (res.success) tags.value = res.data || []
    } catch (err) {
      console.error('加载标签失败:', err)
    }
  }
  await categoriesTask
  filtersLoading.value = false
}

const loadHot = async () => {
  try {
    const res = await getHotSearches()
    if (res.success && Array.isArray(res.data) && res.data.length) {
      hotSearches.value = res.data
    }
  } catch (err) {
    console.error('加载热门搜索失败:', err)
  }
}

onMounted(() => {
  loadFilters()
  loadHot()
  if (keyword.value.trim() || categoryId.value != null || tagId.value != null) {
    doSearch()
  }
})

// 从首页/标签云等带着新 query 跳入时刷新
watch(() => route.query, (query) => {
  if (route.path !== '/search') return
  const nextKeyword = query.keyword || ''
  const nextType = ['all', 'article', 'video'].includes(query.type) ? query.type : 'all'
  const nextCategory = query.categoryId ? Number(query.categoryId) : null
  const nextTag = query.tagId ? Number(query.tagId) : null
  if (nextKeyword === keyword.value && nextType === type.value &&
      nextCategory === categoryId.value && nextTag === tagId.value) return
  keyword.value = nextKeyword
  type.value = nextType
  categoryId.value = nextCategory
  tagId.value = nextTag
  doSearch()
})
</script>

<style scoped>
.search-page {
  max-width: 1000px;
  margin: 0 auto;
}
.search-box {
  margin-bottom: 18px;
}
.hot-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-bottom: 22px;
}
.hot-label {
  font-size: 14px;
  font-weight: 700;
  color: var(--md-on-surface);
}
.hot-chip {
  display: inline-flex;
  align-items: center;
  gap: 7px;
}
.hot-count {
  font-size: 11px;
  color: var(--md-on-surface-variant);
  background: var(--md-surface-container-highest);
  padding: 1px 7px;
  border-radius: 999px;
}
.filter-panel {
  padding: 20px 22px;
  display: grid;
  gap: 14px;
  overflow: hidden;
}
.filter-group {
  display: flex;
  align-items: flex-start;
  gap: 16px;
  min-width: 0;
}
/* 筛选 chip 换行展示，不横向溢出/不出现滚动条（v2.5.0） */
.filter-group .chip-row {
  flex: 1;
  min-width: 0;
  flex-wrap: wrap;
  overflow: visible;
  padding-bottom: 0;
}
.filter-label {
  padding-top: 10px;
}
.filter-loading {
  align-self: center;
  font-size: 13px;
  color: var(--md-on-surface-variant);
}
.filter-label {
  flex: none;
  width: 38px;
  font-size: 14px;
  font-weight: 700;
  color: var(--md-on-surface-variant);
}
.result-count {
  margin-top: 26px;
  font-size: 14px;
  color: var(--md-on-surface-variant);
}
.article-list {
  display: grid;
  gap: 18px;
}
.video-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 22px;
}
@media (max-width: 640px) {
  .filter-group {
    flex-direction: column;
    align-items: flex-start;
    gap: 8px;
  }
  .video-grid {
    grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
    gap: 14px;
  }
}

/* v3.0.0 */ .search-page { color: var(--v3-ink); }

</style>
