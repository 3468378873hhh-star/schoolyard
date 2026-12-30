<template>
  <div class="home-page">
    <!-- Hero（v3.0.0 编辑式刊物：超大刊头 + 极光渐变 + 噪点 + 跑马灯标签带） -->
    <section class="hero">
      <div class="hero-aurora" aria-hidden="true"></div>
      <div class="hero-noise" aria-hidden="true"></div>
      <div class="hero-top mono-meta">
        <span>Campus Journal</span>
        <span class="hero-top-mid serif-it">est. on campus, written by students</span>
        <span>Vol. 03 — 文章 / 视频 / 动态</span>
      </div>
      <h1 class="hero-title">
        校园博客<span class="hero-title-dot">.</span>
        <span class="hero-title-serif serif-it">record &amp; share</span>
      </h1>
      <div class="hero-row">
        <div class="hero-copy">
          <p class="hero-subtitle">记录校园，分享青春。和同学一起留下课堂、社团、晚霞与成长的每个瞬间。</p>
          <SearchBox v-model="searchKeyword" class="hero-search" @search="handleSearch" />
          <div class="hero-actions">
            <button class="btn-primary hero-cta" @click="goWrite">写文章 ↗</button>
            <button class="btn-tonal hero-cta" @click="router.push('/videos')">看视频</button>
            <button class="btn-outline hero-cta" @click="router.push('/feed')">看动态</button>
          </div>
        </div>
        <dl class="hero-stats">
          <div class="hero-stat">
            <dd>{{ articlesLoaded ? total : '—' }}</dd>
            <dt class="mono-meta">Articles 文章</dt>
          </div>
          <div class="hero-stat">
            <dd>{{ categoriesLoaded ? categories.length : '—' }}</dd>
            <dt class="mono-meta">Sections 分类</dt>
          </div>
          <div class="hero-stat">
            <dd>{{ tagsLoading ? '—' : tagCloud.length }}</dd>
            <dt class="mono-meta">Tags 标签</dt>
          </div>
        </dl>
      </div>
      <div v-if="marqueeTags.length" class="marquee" aria-label="热门标签">
        <div class="marquee-track">
          <span v-for="(name, i) in marqueeTags" :key="`a-${i}`" class="marquee-item">
            <button class="marquee-tag" @click="router.push({ path: '/search', query: { keyword: name } })">#{{ name }}</button>
            <span class="marquee-star" aria-hidden="true">✦</span>
          </span>
          <span v-for="(name, i) in marqueeTags" :key="`b-${i}`" class="marquee-item" aria-hidden="true">
            <button class="marquee-tag" tabindex="-1" @click="router.push({ path: '/search', query: { keyword: name } })">#{{ name }}</button>
            <span class="marquee-star">✦</span>
          </span>
        </div>
      </div>
    </section>

    <!-- 精选区：左大卡 + 右细线列表（真实热门数据） -->
    <section v-if="hotLoading || hotArticles.length" class="featured" v-reveal>
      <div class="section-head-row">
        <h2 class="section-heading"><span class="section-index mono-meta">01 / Featured</span>本期精选</h2>
        <router-link to="/videos" class="more-link">视频专题 →</router-link>
      </div>
      <div v-if="hotLoading" class="featured-grid" aria-label="精选加载中">
        <div class="skeleton-card featured-skeleton"><div class="skeleton-cover"></div><div class="skeleton-lines"><div class="skeleton-line title"></div><div class="skeleton-line"></div><div class="skeleton-line short"></div></div></div>
        <div class="skeleton-list"><div v-for="n in 4" :key="n" class="skeleton-line"></div></div>
      </div>
      <div v-else class="featured-grid">
        <ArticleCard :article="hotArticles[0]" :category-name="getCategoryName(hotArticles[0].categoryId)" featured class="featured-main" />
        <ol class="featured-list">
          <li v-for="(hot, index) in hotArticles.slice(1, 6)" :key="hot.id" @click="goToArticle(hot.id)">
            <span class="featured-rank mono-meta">{{ String(index + 2).padStart(2, '0') }}</span>
            <span class="featured-item-main">
              <span class="featured-item-title"><span class="underline-grow">{{ hot.title }}</span></span>
              <span class="mono-meta">{{ hot.authorName || '校园作者' }} · {{ formatCount(hot.viewCount) }} 阅读 · ❤ {{ formatCount(hot.likeCount) }}</span>
            </span>
            <span class="featured-arrow" aria-hidden="true">↗</span>
          </li>
        </ol>
      </div>
    </section>

    <!-- 信息流：粘性胶囊筛选（四流 + 分类）+ 不对称网格 -->
    <section class="flow-section" v-reveal>
      <div class="section-head-row flow-head">
        <h2 class="section-heading"><span class="section-index mono-meta">02 / Feed</span>校园信息流</h2>
        <span class="flow-hint mono-meta">{{ flowHint }}</span>
      </div>

      <div class="filter-bar">
        <div class="flow-tabs" role="tablist" aria-label="信息流切换">
          <button
            v-for="tab in TABS"
            :key="tab.key"
            role="tab"
            :aria-selected="activeFlow === tab.key"
            class="flow-tab"
            :class="{ active: activeFlow === tab.key }"
            @click="switchFlow(tab.key)"
          >{{ tab.label }}</button>
        </div>
        <div class="cat-row" aria-label="按分类筛选">
          <button class="chip" :class="{ active: selectedCategory === 0 }" @click="selectedCategory = 0">全部</button>
          <button
            v-for="category in categories"
            :key="category.id"
            class="chip"
            :class="{ active: selectedCategory === category.id }"
            @click="selectedCategory = category.id"
          >{{ category.name }}</button>
        </div>
      </div>

      <div v-if="!currentUser && (activeFlow === 'recommend' || activeFlow === 'following')" class="login-banner">
        <span>
          {{ activeFlow === 'recommend'
            ? '你正在看热门精选，登录后推荐会按你的兴趣和关注作者定制。'
            : '登录后才能看到你关注作者的最新文章与视频。' }}
        </span>
        <button class="btn-primary small" @click="router.push('/login')">去登录</button>
      </div>

      <div :key="activeFlow" class="flow-body">
        <div v-if="current.loading && !current.items.length" class="skeleton-grid" aria-label="信息流加载中">
          <div v-for="n in 6" :key="n" class="skeleton-video">
            <div class="skeleton-cover"></div>
            <div class="skeleton-lines"><div class="skeleton-line title"></div><div class="skeleton-line short"></div></div>
          </div>
        </div>

        <div v-else-if="current.error && !current.items.length" class="empty-state">
          <div class="empty-state-icon">📡</div>
          <div class="empty-state-title">这一流暂时没加载出来</div>
          <p class="empty-state-text">网络或服务器开小差了，点重试再试一次。</p>
          <div class="empty-state-actions">
            <button class="btn-primary" @click="loadFlow(activeFlow, true)">重新加载</button>
            <button class="btn-tonal" @click="switchFlow('latest')">先看最新</button>
          </div>
        </div>

        <div v-else-if="!selectedCategory && !current.items.length" class="empty-state">
          <div class="empty-state-icon">{{ emptyState.icon }}</div>
          <div class="empty-state-title">{{ emptyState.title }}</div>
          <p class="empty-state-text">{{ emptyState.text }}</p>
          <div class="empty-state-actions">
            <button class="btn-primary" @click="emptyState.primary.action">{{ emptyState.primary.label }}</button>
            <button v-if="emptyState.secondary" class="btn-tonal" @click="emptyState.secondary.action">
              {{ emptyState.secondary.label }}
            </button>
          </div>
        </div>

        <div v-else-if="!filteredItems.length" class="empty-state">
          <div class="empty-state-icon">🗂️</div>
          <div class="empty-state-title">这个分类下暂时没有内容</div>
          <p class="empty-state-text">当前信息流里还没有该分类的文章，换个分类或看全部。</p>
          <div class="empty-state-actions">
            <button class="btn-primary" @click="selectedCategory = 0">看全部</button>
          </div>
        </div>

        <TransitionGroup v-else name="grid" tag="div" class="articles-grid">
          <div
            v-for="(item, index) in filteredItems"
            :key="`${item.kind || 'article'}-${item.id}`"
            class="flow-item"
            :class="{ 'flow-item-lead': index === 0 && !selectedCategory }"
            :style="{ '--i': Math.min(index, 8) }"
          >
            <span v-if="activeFlow === 'recommend' && reasonOf(item)" class="reason-chip">{{ reasonOf(item) }}</span>
            <span v-else-if="activeFlow === 'hot'" class="reason-chip">热度第 {{ index + 1 }} · {{ formatCount(item.viewCount) }} 阅读</span>
            <span v-else-if="activeFlow === 'following'" class="reason-chip">你关注的作者 · {{ item.kind === 'video' ? '视频' : '文章' }}</span>
            <VideoCard v-if="item.kind === 'video'" :video="item" />
            <ArticleCard v-else :article="item" :category-name="getCategoryName(item.categoryId)" :featured="index === 0 && !selectedCategory" />
          </div>
        </TransitionGroup>

        <div v-if="current.items.length && current.hasMore" class="load-more">
          <button class="btn-tonal" :disabled="current.loading" @click="loadMore">
            {{ current.loading ? '加载中…' : '加载更多' }}
          </button>
        </div>
        <p v-else-if="current.items.length && (activeFlow === 'recommend' || activeFlow === 'hot')" class="flow-end mono-meta">
          {{ activeFlow === 'recommend' ? '— 推荐就到这里，去「最新」看看新文章 —' : '— 热门榜单就到这里 —' }}
        </p>
      </div>
    </section>

    <!-- 专题横滑带：Shorts -->
    <section v-if="shortsLoading || shorts.length" class="shorts-section" v-reveal>
      <div class="section-head-row">
        <h2 class="section-heading"><span class="section-index mono-meta">03 / Shorts</span>短视频专题</h2>
        <router-link to="/videos" class="more-link">查看全部 →</router-link>
      </div>
      <div v-if="shortsLoading" class="shorts-row" aria-label="短视频加载中">
        <div v-for="n in 5" :key="n" class="skeleton-video short-card">
          <div class="skeleton-cover short-skeleton-cover"></div>
          <div class="skeleton-lines"><div class="skeleton-line"></div></div>
        </div>
      </div>
      <div v-else class="shorts-row">
        <VideoCard v-for="video in shorts" :key="video.id" :video="video" short class="short-card" />
      </div>
    </section>

    <!-- 标签云 + 分类索引（细线编辑式） -->
    <section v-if="tagCloud.length || categories.length" class="index-section" v-reveal>
      <div class="section-head-row">
        <h2 class="section-heading"><span class="section-index mono-meta">04 / Index</span>标签与分类</h2>
      </div>
      <div class="index-grid">
        <div v-if="tagCloud.length" class="index-block">
          <h3 class="mono-meta index-block-title">Tags 标签云</h3>
          <div class="tag-cloud">
            <button v-for="tag in tagCloud" :key="tag.id" class="cloud-tag" :style="tagStyle(tag)" @click="goTagSearch(tag)">
              #{{ tag.name }}<span v-if="tag.count" class="cloud-count">{{ tag.count }}</span>
            </button>
          </div>
        </div>
        <div v-if="categories.length" class="index-block">
          <h3 class="mono-meta index-block-title">Sections 文章分类</h3>
          <ul class="category-list">
            <li v-for="(category, i) in categories" :key="category.id">
              <router-link :to="`/category/${category.id}`">
                <span class="mono-meta">{{ String(i + 1).padStart(2, '0') }}</span>
                <span class="category-name"><span class="underline-grow">{{ category.name }}</span></span>
                <span aria-hidden="true">↗</span>
              </router-link>
            </li>
          </ul>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { useRouter } from 'vue-router'
// ElMessage 由 unplugin-auto-import + ElementPlusResolver 按需注入（v2.6.0）
import SearchBox from '../components/SearchBox.vue'
import ArticleCard from '../components/ArticleCard.vue'
import VideoCard from '../components/VideoCard.vue'
import { getArticles, getHotArticles } from '../api/article'
import { getCategories } from '../api/category'
import { getRecommendations, getFeed, getTagCloud, getVideoList } from '../api/social'
import { getCurrentUser, formatCount } from '../utils'

const router = useRouter()
const currentUser = ref(getCurrentUser())
const categories = ref([])
const hotArticles = ref([])
const shorts = ref([])
const tagCloud = ref([])
const searchKeyword = ref('')
const total = ref(0)
const articlesLoaded = ref(false)
const categoriesLoaded = ref(false)
const hotLoading = ref(true)
const shortsLoading = ref(true)
const tagsLoading = ref(true)

/**
 * v2.6.0 首页四流，数据来源（均为现有后端接口）：
 * - recommend 推荐：登录 GET /api/smart/recommend?userId&limit（本地算法，返回 reasons）；
 *   未登录降级 GET /api/article/hot 热门精选 + 登录横幅。
 * - following 关注：GET /api/feed?userId（有关注者时后端只返回关注作者的文章+视频，
 *   followedOnly=true；无关注时 followedOnly=false，此时显示空状态引导，不冒充关注流）。
 *   未登录不请求，显示登录提示空状态。
 * - latest 最新：GET /api/article?page&size（后端按发布时间倒序分页）。
 * - hot 热门：GET /api/article/hot?limit=20（按热度）。
 * 每流独立缓存，切 Tab 即时呈现已加载内容，未加载才请求。
 */
const TABS = [
  { key: 'recommend', label: '推荐', icon: '✨' },
  { key: 'following', label: '关注', icon: '👥' },
  { key: 'latest', label: '最新', icon: '🕒' },
  { key: 'hot', label: '热门', icon: '🔥' }
]
const activeFlow = ref('recommend')
// v3.0.0 分类胶囊筛选：在当前信息流内按分类过滤（视频无分类时仅「全部」可见），
// 配合 TransitionGroup 做重排动效；分类页仍可从顶栏/移动分类进入
const selectedCategory = ref(0)
// v3.1.0：分类筛选改为按分类向后端取数（此前只在推荐子集内过滤，
 // 如技术分享实际 7 篇只显示 1 篇）；选中分类时展示该分类文章列表
const categoryItems = ref([])
const categoryLoading = ref(false)
const filteredItems = computed(() =>
  selectedCategory.value ? categoryItems.value : current.value.items
)
watch(selectedCategory, async (catId) => {
  if (!catId) { categoryItems.value = []; return }
  categoryLoading.value = true
  try {
    const res = await getArticles({ categoryId: catId, page: 1, size: 50 })
    categoryItems.value = res.success ? res.data || [] : []
  } catch {
    categoryItems.value = []
  } finally {
    categoryLoading.value = false
  }
})
const marqueeTags = computed(() => {
  const names = tagCloud.value.map((t) => t.name).filter(Boolean)
  return names.length ? names : categories.value.map((c) => c.name).filter(Boolean)
})
const activeTabIndex = computed(() => TABS.findIndex((t) => t.key === activeFlow.value))

const newFlow = () => ({ items: [], loading: false, loaded: false, error: false, page: 1, hasMore: false, reasons: {}, followedOnly: false })
const flows = reactive({
  recommend: newFlow(),
  following: newFlow(),
  latest: newFlow(),
  hot: newFlow()
})
const current = computed(() => flows[activeFlow.value])

const flowHint = computed(() => {
  if (activeFlow.value === 'recommend') return currentUser.value ? '按你的兴趣与关注定制' : '热门精选 · 登录后更懂你'
  if (activeFlow.value === 'following') return currentUser.value ? '关注作者的最新动态' : '登录后查看'
  if (activeFlow.value === 'latest') return '按发布时间倒序'
  return '按阅读与点赞热度'
})

/**
 * 推荐理由：只用真实依据，不编造。
 * 1) 后端 /smart/recommend 返回的 reasons[articleId] / article.reason
 *    （由关注关系、常看标签/分类、协同过滤、热度、新鲜度真实计算）；
 * 2) 未登录降级热门流：理由为「热门文章 · N 阅读」（来自 /article/hot 热度接口与真实阅读数）；
 * 3) 无依据时不显示。
 */
const reasonOf = (item) => {
  const fromApi = flows.recommend.reasons[item.id] || item.reason
  if (fromApi) return fromApi
  if (!currentUser.value && item.viewCount != null) return `热门文章 · ${formatCount(item.viewCount)} 阅读`
  return ''
}

const emptyState = computed(() => {
  if (activeFlow.value === 'following') {
    if (!currentUser.value) {
      return {
        icon: '👥', title: '登录后看关注动态',
        text: '关注喜欢的作者后，他们的新文章和视频会出现在这里。',
        primary: { label: '去登录', action: () => router.push('/login') },
        secondary: { label: '先看推荐', action: () => switchFlow('recommend') }
      }
    }
    return {
      icon: '🌱', title: '还没有关注作者的新动态',
      text: '你关注的作者暂时没有新内容，或还没有关注任何作者。去发现创作者，订阅几位吧。',
      primary: { label: '去发现创作者', action: () => router.push('/videos') },
      secondary: { label: '看推荐', action: () => switchFlow('recommend') }
    }
  }
  if (activeFlow.value === 'recommend') {
    return {
      icon: '✨', title: '暂时没有推荐',
      text: '先去看看最新文章，多读几篇后推荐会更懂你。',
      primary: { label: '看最新', action: () => switchFlow('latest') },
      secondary: { label: '写文章', action: goWrite }
    }
  }
  if (activeFlow.value === 'hot') {
    return {
      icon: '🔥', title: '暂无热门文章',
      text: '还没有文章积累起热度，来写下第一篇吧。',
      primary: { label: '写文章', action: goWrite },
      secondary: { label: '看最新', action: () => switchFlow('latest') }
    }
  }
  return {
    icon: '📝', title: '暂无文章',
    text: '这里还空着，来写下校园里的第一篇故事吧。',
    primary: { label: '✍️ 写第一篇文章', action: goWrite },
    secondary: { label: '先去看视频', action: () => router.push('/videos') }
  }
})

const switchFlow = (key) => {
  activeFlow.value = key
  if (!flows[key].loaded && !flows[key].loading) loadFlow(key)
}

const loadFlow = async (key, force = false) => {
  const flow = flows[key]
  if (flow.loading) return
  if (key === 'following' && !currentUser.value) {
    flow.loaded = true
    flow.items = []
    return
  }
  flow.loading = true
  flow.error = false
  if (force) flow.page = 1
  try {
    if (key === 'recommend') {
      if (currentUser.value) {
        const res = await getRecommendations({ userId: currentUser.value.id, limit: 10 })
        if (!res.success) throw new Error('recommend failed')
        flow.items = res.data || []
        flow.reasons = res.reasons || {}
      } else {
        // 未登录降级：热门精选（真实热度接口）
        const res = await getHotArticles(10)
        if (!res.success) throw new Error('hot failed')
        flow.items = res.data || []
        flow.reasons = {}
      }
      flow.hasMore = false
    } else if (key === 'following') {
      const res = await getFeed({ userId: currentUser.value.id, page: flow.page, size: 10 })
      if (!res.success) throw new Error('feed failed')
      flow.followedOnly = !!res.followedOnly
      // 无关注作者时后端返回发现流，不能冒充关注流：按空状态引导关注
      const list = flow.followedOnly ? res.data || [] : []
      flow.items = flow.page === 1 ? list : [...flow.items, ...list]
      flow.hasMore = flow.followedOnly && flow.items.length < (res.total ?? flow.items.length) && list.length === 10
    } else if (key === 'latest') {
      const res = await getArticles({ page: flow.page, size: 10 })
      if (!res.success) throw new Error('latest failed')
      const list = res.data || []
      flow.items = flow.page === 1 ? list : [...flow.items, ...list]
      total.value = res.total ?? flow.items.length
      articlesLoaded.value = true
      flow.hasMore = flow.items.length < total.value && list.length === 10
    } else if (key === 'hot') {
      const res = await getHotArticles(20)
      if (!res.success) throw new Error('hot failed')
      flow.items = res.data || []
      flow.hasMore = false
    }
    flow.loaded = true
  } catch (err) {
    console.error(`加载${key}流失败:`, err)
    flow.error = true
    flow.loaded = true
  } finally {
    flow.loading = false
  }
}

const loadMore = () => {
  const flow = current.value
  flow.page += 1
  loadFlow(activeFlow.value)
}

onMounted(() => {
  loadFlow('recommend')
  loadFlow('latest') // 预加载最新流并填充 Hero 文章总数
  loadCategories()
  loadHotArticles()
  loadShorts()
  loadTagCloud()
})

const loadCategories = async () => {
  try {
    const res = await getCategories()
    if (res.success) categories.value = res.data || []
  } catch (err) {
    console.error('加载分类失败:', err)
  } finally {
    categoriesLoaded.value = true
  }
}

const loadHotArticles = async () => {
  hotLoading.value = true
  try {
    const res = await getHotArticles(5)
    if (res.success) hotArticles.value = res.data || []
  } catch (err) {
    console.error('加载热门文章失败:', err)
  } finally {
    hotLoading.value = false
  }
}

const loadShorts = async () => {
  shortsLoading.value = true
  try {
    const res = await getVideoList({ shortOnly: true, sort: 'hot', page: 1, size: 12 })
    if (res.success) shorts.value = res.data || []
  } catch (err) {
    console.error('加载短视频失败:', err)
  } finally {
    shortsLoading.value = false
  }
}

const loadTagCloud = async () => {
  tagsLoading.value = true
  try {
    const res = await getTagCloud()
    if (res.success) tagCloud.value = res.data || []
  } catch (err) {
    console.error('加载标签云失败:', err)
  } finally {
    tagsLoading.value = false
  }
}

const handleSearch = (value) => {
  router.push({ path: '/search', query: value ? { keyword: value } : {} })
}

const getCategoryName = (categoryId) => categories.value.find((c) => c.id === categoryId)?.name || ''
const goToArticle = (id) => router.push(`/article/${id}`)
const goTagSearch = (tag) => router.push({ path: '/search', query: { tagId: tag.id } })

const goWrite = () => {
  if (!currentUser.value) {
    ElMessage.warning('请先登录后再写文章')
    router.push('/login')
    return
  }
  router.push('/write')
}

// 标签云字号随热度变化，颜色优先用后端返回的 color
const tagStyle = (tag) => {
  const max = Math.max(...tagCloud.value.map((t) => t.count || 1), 1)
  const ratio = (tag.count || 1) / max
  return { fontSize: `${13 + Math.round(ratio * 6)}px` }
}
</script>

<style scoped>
.home-page { min-width: 0; }

/* ---------- Hero：编辑式刊头 ---------- */
.hero {
  position: relative; overflow: hidden; isolation: isolate;
  border: 1px solid var(--v3-line); border-radius: 32px;
  background: var(--v3-card);
  padding: clamp(24px, 4.5vw, 52px) clamp(20px, 4.5vw, 56px) 0;
  margin-bottom: 8px;
}
.hero-aurora {
  position: absolute; inset: 0; z-index: -2; pointer-events: none;
  background:
    radial-gradient(720px 420px at 88% -12%, rgba(198, 242, 78, 0.5), transparent 62%),
    radial-gradient(640px 420px at -8% 108%, rgba(94, 234, 212, 0.38), transparent 60%),
    radial-gradient(560px 380px at 58% 118%, rgba(196, 181, 253, 0.42), transparent 62%);
}
html.dark .hero-aurora {
  background:
    radial-gradient(720px 420px at 88% -12%, rgba(198, 242, 78, 0.22), transparent 62%),
    radial-gradient(640px 420px at -8% 108%, rgba(45, 212, 191, 0.16), transparent 60%),
    radial-gradient(560px 380px at 58% 118%, rgba(167, 139, 250, 0.2), transparent 62%);
}
.hero-noise {
  position: absolute; inset: 0; z-index: -1; pointer-events: none; opacity: 0.04;
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='160' height='160'%3E%3Cfilter id='n'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='0.9' numOctaves='2'/%3E%3C/filter%3E%3Crect width='160' height='160' filter='url(%23n)'/%3E%3C/svg%3E");
}
.hero-top {
  display: flex; align-items: baseline; justify-content: space-between; gap: 16px; flex-wrap: wrap;
  padding-bottom: 18px; border-bottom: 1px solid var(--v3-line);
  animation: hero-rise 0.7s var(--md-ease-out) both;
}
.hero-top-mid { font-size: 15px; letter-spacing: 0; text-transform: none; color: var(--v3-muted); }
.hero-title {
  margin-top: clamp(20px, 3.5vw, 40px);
  font-size: clamp(40px, 8vw, 96px); font-weight: 900;
  line-height: 1.02; letter-spacing: -0.03em; color: var(--v3-ink);
  animation: hero-rise 0.7s var(--md-ease-out) 0.06s both;
}
.hero-title-dot { color: var(--v3-accent); -webkit-text-stroke: 1.5px rgba(17,17,16,0.35); }
.hero-title-serif {
  display: inline-block; margin-left: 0.18em;
  font-size: 0.42em; letter-spacing: -0.01em; color: var(--v3-muted); vertical-align: baseline;
}
@keyframes hero-rise { from { opacity: 0; transform: translateY(20px); } to { opacity: 1; transform: none; } }
.hero-row {
  display: grid; grid-template-columns: minmax(0, 1.3fr) minmax(240px, 0.7fr);
  gap: clamp(24px, 4vw, 56px); align-items: end;
  margin-top: clamp(20px, 3vw, 34px);
  animation: hero-rise 0.7s var(--md-ease-out) 0.14s both;
}
.hero-subtitle { max-width: 32em; font-size: clamp(15px, 1.6vw, 17.5px); line-height: 1.8; color: var(--v3-muted); }
.hero-search { max-width: 560px; margin-top: 24px; }
.hero-actions { display: flex; gap: 10px; margin-top: 16px; flex-wrap: wrap; }
.hero-cta { min-height: 48px; padding: 12px 28px; font-size: 15px; }
.hero-stats { display: grid; grid-template-columns: repeat(3, 1fr); border-top: 1px solid var(--v3-line); }
.hero-stat { padding: 18px 14px 4px 0; }
.hero-stat + .hero-stat { border-left: 1px solid var(--v3-line); padding-left: 16px; }
.hero-stat dd { font-size: clamp(26px, 3.2vw, 38px); font-weight: 900; line-height: 1.05; letter-spacing: -0.03em; color: var(--v3-ink); font-variant-numeric: tabular-nums; }
.hero-stat dt { margin-top: 6px; white-space: nowrap; font-size: 10px; letter-spacing: 0.1em; }

/* 跑马灯标签带 */
.marquee {
  margin: clamp(26px, 3.5vw, 40px) calc(-1 * clamp(20px, 4.5vw, 56px)) 0;
  border-top: 1px solid var(--v3-line);
  overflow: hidden; padding: 12px 0;
  -webkit-mask-image: linear-gradient(90deg, transparent, #000 6%, #000 94%, transparent);
  mask-image: linear-gradient(90deg, transparent, #000 6%, #000 94%, transparent);
}
.marquee-track { display: flex; width: max-content; animation: marquee 36s linear infinite; }
.marquee:hover .marquee-track { animation-play-state: paused; }
@keyframes marquee { from { transform: translateX(0); } to { transform: translateX(-50%); } }
.marquee-item { display: inline-flex; align-items: center; gap: 18px; padding-right: 18px; }
.marquee-tag {
  border: none; background: transparent; cursor: pointer; font-family: inherit;
  font-size: 15px; font-weight: 800; letter-spacing: -0.01em; color: var(--v3-ink);
  min-height: 36px; padding: 4px 2px; white-space: nowrap;
}
.marquee-tag:hover { background: var(--v3-accent); color: #111110; border-radius: 999px; padding: 4px 14px; }
.marquee-star { color: var(--v3-muted); font-size: 12px; }

/* ---------- 区块标题 ---------- */
.section-head-row { display: flex; align-items: baseline; justify-content: space-between; gap: 16px; }
.section-head-row .section-heading { margin-bottom: 20px; }
.section-index { align-self: center; padding: 5px 12px; border: 1px solid var(--v3-line); border-radius: 999px; background: var(--v3-card); white-space: nowrap; }
.more-link { font-size: 14px; font-weight: 800; text-decoration: none; white-space: nowrap; color: var(--v3-ink); }
.more-link:hover { text-decoration: underline; text-underline-offset: 4px; }

/* ---------- 精选区 ---------- */
.featured-grid { display: grid; grid-template-columns: minmax(0, 1.25fr) minmax(300px, 0.75fr); gap: 24px; align-items: stretch; }
.featured-main { min-height: 100%; }
.featured-list { list-style: none; display: flex; flex-direction: column; }
.featured-list li {
  flex: 1; display: flex; align-items: center; gap: 16px;
  padding: 14px 6px; border-top: 1px solid var(--v3-line); cursor: pointer;
  transition: background-color var(--md-motion-fast), padding-left var(--md-motion-fast);
}
.featured-list li:last-child { border-bottom: 1px solid var(--v3-line); }
.featured-list li:hover { background: var(--v3-card); padding-left: 14px; border-radius: 12px; }
.featured-rank { flex: none; font-size: 13px; font-weight: 800; color: var(--v3-muted); }
.featured-list li:first-child .featured-rank { color: var(--v3-ink); background: var(--v3-accent); border-radius: 999px; padding: 2px 9px; }
.featured-item-main { flex: 1; min-width: 0; display: grid; gap: 3px; }
.featured-item-title {
  font-size: 16.5px; font-weight: 800; letter-spacing: -0.01em; line-height: 1.45; color: var(--v3-ink);
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;
}
.featured-arrow { flex: none; color: var(--v3-muted); transition: transform var(--md-motion-fast), color var(--md-motion-fast); }
.featured-list li:hover .featured-arrow { transform: translate(2px, -2px); color: var(--v3-ink); }
.featured-skeleton { min-height: 240px; }

/* ---------- 筛选栏（粘性胶囊） ---------- */
.filter-bar {
  position: sticky; top: 74px; z-index: 60;
  display: flex; align-items: center; gap: 12px;
  padding: 8px; margin-bottom: 22px; border-radius: 999px;
  background: var(--v3-glass);
  backdrop-filter: blur(16px) saturate(1.4);
  -webkit-backdrop-filter: blur(16px) saturate(1.4);
  border: 1px solid var(--v3-line); box-shadow: var(--md-shadow-1);
}
.flow-tabs { flex: none; display: flex; gap: 2px; padding: 3px; border-radius: 999px; background: var(--v3-soft); }
.flow-tab {
  min-height: 40px; border: none; background: transparent; border-radius: 999px;
  font-family: inherit; font-size: 14.5px; font-weight: 700; color: var(--v3-muted);
  padding: 8px 20px; cursor: pointer; white-space: nowrap;
  transition: background-color var(--md-motion-fast), color var(--md-motion-fast), transform var(--md-motion-fast);
}
.flow-tab:hover { color: var(--v3-ink); }
.flow-tab:active { transform: scale(0.96); }
.flow-tab.active { background: var(--v3-ink); color: var(--v3-bg); font-weight: 800; }
html.dark .flow-tab.active { background: var(--v3-accent); color: #111110; }
.cat-row { flex: 1; min-width: 0; display: flex; gap: 7px; overflow-x: auto; scrollbar-width: none; padding: 2px; }
.cat-row::-webkit-scrollbar { display: none; }
.flow-hint { white-space: nowrap; }
.login-banner {
  display: flex; align-items: center; justify-content: space-between; gap: 16px; flex-wrap: wrap;
  padding: 16px 22px; margin-bottom: 20px; border-radius: 20px;
  font-size: 14.5px; line-height: 1.7;
  background: var(--v3-accent-soft); border: 1px solid var(--v3-line); color: var(--v3-ink);
}
.flow-body { animation: flow-in 0.35s var(--md-ease-out) both; }
@keyframes flow-in { from { opacity: 0; transform: translateY(10px); } to { opacity: 1; transform: none; } }

/* 文章网格：首行 1 大（跨 2 列 2 行）+ 2 小，其余三列 */
.articles-grid {
  position: relative;
  display: grid; grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 20px; grid-auto-flow: dense;
}
.flow-item { position: relative; min-width: 0; animation: flow-in 0.5s var(--md-ease-out) both; animation-delay: calc(var(--i) * 55ms); }
.flow-item-lead { grid-column: span 2; grid-row: span 2; }
.articles-grid :deep(.article-card) { flex-direction: column; gap: 0; padding: 12px; }
.articles-grid :deep(.cover-wrap) { width: 100%; height: auto; aspect-ratio: 16 / 9; border-radius: 16px; }
.articles-grid :deep(.article-info) { padding: 16px 8px 6px; }
.articles-grid :deep(.article-card.featured .cover-wrap) { width: 100%; height: auto; }
.articles-grid .flow-item-lead :deep(.cover-wrap) { aspect-ratio: 16 / 8.2; }
.articles-grid .flow-item-lead :deep(.article-title) { font-size: clamp(22px, 2.6vw, 30px); }
.articles-grid .flow-item-lead :deep(.article-summary) { -webkit-line-clamp: 3; font-size: 15px; }
.reason-chip {
  position: absolute; top: 22px; left: 22px; z-index: 2;
  max-width: calc(100% - 44px); white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
  font-size: 11.5px; font-weight: 800; letter-spacing: 0.02em;
  color: #111110; background: var(--v3-accent);
  padding: 4px 12px; border-radius: 999px; pointer-events: none;
}
.load-more { display: flex; justify-content: center; margin-top: 30px; }
.flow-end { text-align: center; margin-top: 30px; }

/* ---------- Shorts 专题带 ---------- */
.shorts-row { display: flex; gap: 16px; overflow-x: auto; padding: 4px 2px 16px; scroll-snap-type: x proximity; scrollbar-width: none; }
.shorts-row::-webkit-scrollbar { display: none; }
.short-card { flex: none; width: 176px; scroll-snap-align: start; }
.short-skeleton-cover { aspect-ratio: 9 / 16; height: auto; }

/* ---------- 标签与分类索引 ---------- */
.index-grid { display: grid; grid-template-columns: minmax(0, 1.2fr) minmax(280px, 0.8fr); gap: 24px; align-items: start; }
.index-block { background: var(--v3-card); border: 1px solid var(--v3-line); border-radius: 24px; padding: 24px; }
.index-block-title { padding-bottom: 14px; border-bottom: 1px solid var(--v3-line); margin-bottom: 18px; }
.tag-cloud { display: flex; flex-wrap: wrap; gap: 9px; }
.cloud-tag {
  border: 1px solid var(--v3-line); background: var(--v3-bg); color: var(--v3-ink);
  min-height: 38px; padding: 7px 16px; border-radius: 999px;
  cursor: pointer; font-family: inherit; font-weight: 700;
  display: inline-flex; align-items: center; gap: 7px;
  transition: transform var(--md-motion-fast), background-color var(--md-motion-fast), border-color var(--md-motion-fast);
}
.cloud-tag:hover { transform: translateY(-2px); background: var(--v3-accent); color: #111110; border-color: var(--v3-accent); }
.cloud-tag:active { transform: scale(0.96); }
.cloud-count { font-family: var(--md-font-mono); font-size: 11px; opacity: 0.65; }
.category-list { list-style: none; }
.category-list li a {
  display: flex; align-items: center; gap: 14px; min-height: 48px;
  padding: 10px 6px; border-top: 1px solid var(--v3-line);
  color: var(--v3-ink); text-decoration: none; font-size: 15.5px; font-weight: 800; letter-spacing: -0.01em;
  transition: padding-left var(--md-motion-fast), background-color var(--md-motion-fast);
}
.category-list li:first-child a { border-top: none; }
.category-list li a:hover { padding-left: 14px; background: var(--v3-bg); border-radius: 10px; }
.category-name { flex: 1; }

/* ---------- 移动布局 ---------- */
@media (max-width: 1020px) {
  .articles-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .flow-item-lead { grid-column: span 2; grid-row: auto; }
  .featured-grid, .index-grid { grid-template-columns: minmax(0, 1fr); }
}
@media (max-width: 760px) {
  .hero { border-radius: 26px; }
  .hero-title-serif { display: block; margin: 8px 0 0; font-size: 0.38em; }
  .hero-row { grid-template-columns: minmax(0, 1fr); }
  .hero-top-mid { display: none; }
  .articles-grid { grid-template-columns: minmax(0, 1fr); }
  .flow-item-lead { grid-column: auto; }
  .filter-bar { flex-direction: column; align-items: stretch; border-radius: 26px; top: 118px; }
  .flow-tabs { overflow-x: auto; scrollbar-width: none; }
  .flow-tabs::-webkit-scrollbar { display: none; }
  .flow-tab { flex: 1 0 auto; padding: 8px 14px; }
  .short-card { width: 140px; }
  .flow-hint { display: none; }
}
html[data-view='mobile'] .hero-row { grid-template-columns: minmax(0, 1fr); }
html[data-view='mobile'] .hero-title { font-size: clamp(40px, 13vw, 64px); }
html[data-view='mobile'] .hero-title-serif { display: block; margin: 8px 0 0; }
html[data-view='mobile'] .articles-grid { grid-template-columns: minmax(0, 1fr); }
html[data-view='mobile'] .flow-item-lead { grid-column: auto; grid-row: auto; }
html[data-view='mobile'] .featured-grid, html[data-view='mobile'] .index-grid { grid-template-columns: minmax(0, 1fr); }
html[data-view='mobile'] .filter-bar { flex-direction: column; align-items: stretch; border-radius: 26px; top: 122px; }
html[data-view='mobile'] .flow-tabs { overflow-x: auto; scrollbar-width: none; }
html[data-view='mobile'] .flow-tab { flex: 1 0 auto; min-height: 44px; }
html[data-view='mobile'] .short-card { width: 140px; }
@media (prefers-reduced-motion: reduce) {
  .marquee-track { animation: none; flex-wrap: wrap; width: auto; }
  .hero-top, .hero-title, .hero-row, .flow-body, .flow-item { animation: none; }
}
</style>
