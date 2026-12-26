<template>
  <div class="home-page">
    <!-- Hero（v2.6.0 前沿现代重做：流体渐变光晕 + 玻璃拟态 + 大字排版，纯 CSS 无外部素材） -->
    <section class="hero">
      <div class="hero-orb orb-a" aria-hidden="true"></div>
      <div class="hero-orb orb-b" aria-hidden="true"></div>
      <div class="hero-orb orb-c" aria-hidden="true"></div>
      <div class="hero-grid" aria-hidden="true"></div>
      <div class="hero-inner">
        <div class="hero-copy">
          <span class="hero-eyebrow"><i class="live-dot"></i>校园社区 · 文章 / 视频 / 动态</span>
          <h1 class="hero-title">记录校园<br /><span class="hero-title-accent">分享青春</span></h1>
          <p class="hero-subtitle">和同学一起留下校园里的每个瞬间——课堂、社团、晚霞与成长。</p>
          <SearchBox v-model="searchKeyword" class="hero-search" @search="handleSearch" />
          <div class="hero-actions">
            <button class="btn-primary hero-cta" @click="router.push('/videos')">▶ 看视频</button>
            <button class="btn-tonal hero-cta glass-btn" @click="goWrite">✍️ 写文章</button>
            <button class="btn-tonal hero-cta glass-btn" @click="router.push('/feed')">📰 看动态</button>
          </div>
          <!-- 数据条：均为接口真实返回，未加载时显示占位符 -->
          <dl class="hero-stats">
            <div class="hero-stat">
              <dd>{{ articlesLoaded ? total : '—' }}</dd>
              <dt>篇文章</dt>
            </div>
            <div class="hero-stat">
              <dd>{{ categoriesLoaded ? categories.length : '—' }}</dd>
              <dt>个分类</dt>
            </div>
            <div class="hero-stat">
              <dd>{{ tagsLoading ? '—' : tagCloud.length }}</dd>
              <dt>个标签</dt>
            </div>
          </dl>
        </div>

        <!-- 右侧玻璃信息卡：内容全部来自真实接口（热门第一 / 热门标签） -->
        <div class="hero-panel" aria-label="校园热点">
          <div class="glass-card hot-card" :class="{ clickable: hotArticles.length }" @click="hotArticles.length && goToArticle(hotArticles[0].id)">
            <div class="glass-card-head"><span>🔥 正在热议</span><span class="glass-badge">HOT</span></div>
            <template v-if="hotArticles.length">
              <p class="hot-card-title">{{ hotArticles[0].title }}</p>
              <p class="hot-card-meta">
                {{ hotArticles[0].authorName || '校园作者' }} · 👁 {{ formatCount(hotArticles[0].viewCount) }} 阅读
                · ❤ {{ formatCount(hotArticles[0].likeCount) }}
              </p>
            </template>
            <p v-else class="hot-card-meta">{{ hotLoading ? '热门加载中…' : '暂无热门文章，来写第一篇吧' }}</p>
          </div>
          <div class="glass-card tags-card">
            <div class="glass-card-head"><span>🏷️ 热门标签</span></div>
            <div v-if="tagCloud.length" class="hero-tags">
              <button v-for="tag in tagCloud.slice(0, 6)" :key="tag.id" class="hero-tag" @click="goTagSearch(tag)">
                #{{ tag.name }}
              </button>
            </div>
            <p v-else class="hot-card-meta">{{ tagsLoading ? '标签加载中…' : '暂无标签' }}</p>
          </div>
        </div>
      </div>
    </section>

    <!-- Shorts 横滑条（v2.5.0 保留） -->
    <section v-if="shortsLoading || shorts.length" class="shorts-section">
      <div class="section-head-row">
        <h2 class="section-heading"><span class="section-index">01</span><span class="shorts-logo">⚡</span> Shorts 短视频</h2>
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

    <!-- 信息流 + 侧栏 -->
    <div class="content-wrapper">
      <div class="articles-section">
        <div class="section-head-row flow-head">
          <h2 class="section-heading"><span class="section-index">02</span>校园信息流</h2>
          <span class="flow-hint">{{ flowHint }}</span>
        </div>

        <!-- 四流 Tab：玻璃胶囊 + 滑动指示器，移动端可横滑、点击即时切换（已加载流走缓存） -->
        <div class="flow-tabs" role="tablist" aria-label="信息流切换" :style="{ '--tab-index': activeTabIndex }">
          <div class="flow-tabs-track">
          <span class="flow-tab-indicator" aria-hidden="true"></span>
          <button
            v-for="tab in TABS"
            :key="tab.key"
            role="tab"
            :aria-selected="activeFlow === tab.key"
            class="flow-tab"
            :class="{ active: activeFlow === tab.key }"
            @click="switchFlow(tab.key)"
          >
            <span class="flow-tab-icon">{{ tab.icon }}</span>{{ tab.label }}
          </button>
          </div>
        </div>

        <!-- 未登录横幅：推荐降级热门 / 关注需登录 -->
        <div v-if="!currentUser && (activeFlow === 'recommend' || activeFlow === 'following')" class="login-banner">
          <span>
            {{ activeFlow === 'recommend'
              ? '👋 你正在看热门精选，登录后推荐会按你的兴趣和关注作者定制。'
              : '👋 登录后才能看到你关注作者的最新文章与视频。' }}
          </span>
          <button class="btn-primary small" @click="router.push('/login')">去登录</button>
        </div>

        <!-- 流内容 -->
        <div :key="activeFlow" class="flow-body">
          <div v-if="current.loading && !current.items.length" class="skeleton-list" aria-label="信息流加载中">
            <div v-for="n in 3" :key="n" class="skeleton-card">
              <div class="skeleton-cover"></div>
              <div class="skeleton-lines">
                <div class="skeleton-line title"></div>
                <div class="skeleton-line"></div>
                <div class="skeleton-line short"></div>
              </div>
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

          <div v-else-if="!current.items.length" class="empty-state">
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

          <div v-else class="articles-list">
            <div v-for="(item, index) in current.items" :key="`${item.kind || 'article'}-${item.id}`" class="flow-item" :style="{ '--i': Math.min(index, 8) }">
              <span v-if="activeFlow === 'recommend' && reasonOf(item)" class="reason-chip">✨ {{ reasonOf(item) }}</span>
              <span v-else-if="activeFlow === 'hot'" class="reason-chip hot-chip">🔥 热度第 {{ index + 1 }} · 👁 {{ formatCount(item.viewCount) }}</span>
              <span v-else-if="activeFlow === 'following'" class="reason-chip follow-chip">👤 你关注的作者 · {{ item.kind === 'video' ? '视频' : '文章' }}</span>
              <VideoCard v-if="item.kind === 'video'" :video="item" />
              <ArticleCard v-else :article="item" :category-name="getCategoryName(item.categoryId)" :featured="index === 0 && (activeFlow === 'recommend' || activeFlow === 'hot')" />
            </div>
          </div>

          <div v-if="current.items.length && current.hasMore" class="load-more">
            <button class="btn-tonal" :disabled="current.loading" @click="loadMore">
              {{ current.loading ? '加载中…' : '加载更多' }}
            </button>
          </div>
          <p v-else-if="current.items.length && (activeFlow === 'recommend' || activeFlow === 'hot')" class="flow-end">
            {{ activeFlow === 'recommend' ? '— 推荐就到这里，去「最新」看看新文章 —' : '— 热门榜单就到这里 —' }}
          </p>
        </div>
      </div>

      <aside class="sidebar">
        <div class="sidebar-section">
          <h3>🔥 热门排行</h3>
          <div v-if="hotLoading" class="skeleton-list" aria-label="热门排行加载中">
            <div v-for="n in 3" :key="n" class="skeleton-line"></div>
          </div>
          <ol v-else class="hot-list">
            <li v-for="(hot, index) in hotArticles" :key="hot.id" @click="goToArticle(hot.id)">
              <span class="hot-rank" :class="{ top: index < 3 }">{{ index + 1 }}</span>
              <span class="hot-title">{{ hot.title }}</span>
              <span class="hot-views">👁 {{ formatCount(hot.viewCount) }}</span>
            </li>
          </ol>
          <p v-if="!hotLoading && !hotArticles.length" class="hot-empty">暂无热门文章</p>
        </div>

        <div v-if="tagsLoading || tagCloud.length" class="sidebar-section">
          <h3>🏷️ 标签云</h3>
          <div v-if="tagsLoading" class="skeleton-list" aria-label="标签云加载中">
            <div class="skeleton-line"></div>
            <div class="skeleton-line short"></div>
          </div>
          <div v-else class="tag-cloud">
            <button v-for="tag in tagCloud" :key="tag.id" class="cloud-tag" :style="tagStyle(tag)" @click="goTagSearch(tag)">
              {{ tag.name }}<span v-if="tag.count" class="cloud-count">{{ tag.count }}</span>
            </button>
          </div>
        </div>

        <div class="sidebar-section">
          <h3>📂 文章分类</h3>
          <div v-if="!categoriesLoaded" class="skeleton-list" aria-label="分类加载中">
            <div v-for="n in 3" :key="n" class="skeleton-line"></div>
          </div>
          <ul v-else class="category-list">
            <li v-for="category in categories" :key="category.id">
              <router-link :to="`/category/${category.id}`">{{ category.name }}</router-link>
            </li>
          </ul>
          <p v-if="categoriesLoaded && !categories.length" class="hot-empty">暂无分类</p>
        </div>

        <div class="sidebar-section">
          <h3>📊 统计信息</h3>
          <div class="stats">
            <div class="stat-item">
              <span class="stat-value">{{ articlesLoaded ? total : '—' }}</span>
              <span class="stat-label">文章数</span>
            </div>
            <div class="stat-item">
              <span class="stat-value">{{ categoriesLoaded ? categories.length : '—' }}</span>
              <span class="stat-label">分类数</span>
            </div>
          </div>
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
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
  const style = { fontSize: `${13 + Math.round(ratio * 6)}px` }
  if (tag.color) {
    style.background = tag.color
    style.color = '#fff'
  }
  return style
}
</script>

<style scoped>
.home-page { min-width: 0; }

/* ---------- Hero：流体渐变 + 玻璃拟态 + 编辑式大字 ---------- */
.hero {
  position: relative;
  overflow: hidden;
  isolation: isolate;
  border-radius: 32px;
  border: 1px solid color-mix(in srgb, var(--md-outline-variant) 45%, transparent);
  background:
    radial-gradient(900px 480px at 85% -10%, color-mix(in srgb, #7c5cff 34%, transparent), transparent 62%),
    radial-gradient(760px 460px at -10% 110%, color-mix(in srgb, #00c2ff 26%, transparent), transparent 60%),
    radial-gradient(560px 380px at 55% 115%, color-mix(in srgb, #ff5ca8 20%, transparent), transparent 62%),
    linear-gradient(140deg, var(--md-surface-container-low) 0%, var(--md-primary-container) 130%);
  box-shadow: var(--md-shadow-2);
  padding: clamp(28px, 5vw, 56px);
  margin-bottom: var(--md-space-3);
}
html.dark .hero {
  background:
    radial-gradient(900px 480px at 85% -10%, rgba(124, 92, 255, 0.34), transparent 62%),
    radial-gradient(760px 460px at -10% 110%, rgba(0, 194, 255, 0.22), transparent 60%),
    radial-gradient(560px 380px at 55% 115%, rgba(255, 92, 168, 0.18), transparent 62%),
    linear-gradient(140deg, #17141f 0%, #241b3d 130%);
}
.hero-orb {
  position: absolute;
  border-radius: 50%;
  filter: blur(56px);
  pointer-events: none;
  z-index: -1;
  will-change: transform;
}
.orb-a { width: 380px; height: 380px; right: -90px; top: -150px; background: rgba(124, 92, 255, 0.5); animation: orb-drift 16s ease-in-out infinite alternate; }
.orb-b { width: 300px; height: 300px; left: -110px; bottom: -140px; background: rgba(0, 194, 255, 0.42); animation: orb-drift 20s ease-in-out infinite alternate-reverse; }
.orb-c { width: 220px; height: 220px; left: 46%; bottom: -130px; background: rgba(255, 92, 168, 0.36); animation: orb-drift 18s ease-in-out infinite alternate; }
@keyframes orb-drift {
  from { transform: translate3d(0, 0, 0) scale(1); }
  to { transform: translate3d(-46px, 34px, 0) scale(1.14); }
}
.hero-grid {
  position: absolute;
  inset: 0;
  z-index: -1;
  background:
    linear-gradient(color-mix(in srgb, var(--md-on-surface) 5%, transparent) 1px, transparent 1px),
    linear-gradient(90deg, color-mix(in srgb, var(--md-on-surface) 5%, transparent) 1px, transparent 1px);
  background-size: 44px 44px;
  -webkit-mask-image: radial-gradient(720px 420px at 30% 20%, #000 30%, transparent 78%);
  mask-image: radial-gradient(720px 420px at 30% 20%, #000 30%, transparent 78%);
  pointer-events: none;
}
.hero-inner {
  display: grid;
  grid-template-columns: minmax(0, 1.25fr) minmax(260px, 0.75fr);
  gap: clamp(24px, 4vw, 52px);
  align-items: center;
}
.hero-copy { min-width: 0; animation: hero-rise 0.7s var(--md-ease-out) both; }
@keyframes hero-rise {
  from { opacity: 0; transform: translateY(18px); }
  to { opacity: 1; transform: none; }
}
.hero-eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  min-height: 32px;
  padding: 5px 16px;
  border-radius: var(--md-radius-full);
  background: var(--md-glass);
  backdrop-filter: blur(14px) saturate(1.4);
  -webkit-backdrop-filter: blur(14px) saturate(1.4);
  border: 1px solid color-mix(in srgb, #fff 55%, transparent);
  box-shadow: inset 0 1px 0 color-mix(in srgb, #fff 65%, transparent), var(--md-shadow-1);
  color: var(--md-on-surface-variant);
  font-size: var(--md-type-label);
  font-weight: 700;
  letter-spacing: 0.08em;
}
html.dark .hero-eyebrow { border-color: rgba(255, 255, 255, 0.16); box-shadow: inset 0 1px 0 rgba(255,255,255,0.14), var(--md-shadow-1); }
.live-dot {
  width: 8px; height: 8px; border-radius: 50%;
  background: #22c55e;
  box-shadow: 0 0 0 0 rgba(34, 197, 94, 0.55);
  animation: live-pulse 2s ease-out infinite;
}
@keyframes live-pulse {
  70% { box-shadow: 0 0 0 8px rgba(34, 197, 94, 0); }
  100% { box-shadow: 0 0 0 0 rgba(34, 197, 94, 0); }
}
.hero-title {
  margin-top: 22px;
  font-size: clamp(46px, 7.2vw, 84px);
  font-weight: 900;
  line-height: 1.04;
  letter-spacing: -0.015em;
  color: var(--md-on-surface);
}
.hero-title-accent {
  background: linear-gradient(92deg, #7c5cff 0%, #00a8ff 52%, #ff5ca8 105%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}
.hero-subtitle {
  margin-top: 18px;
  max-width: 34em;
  font-size: clamp(15px, 1.6vw, 17px);
  line-height: 1.75;
  color: var(--md-on-surface-variant);
}
.hero-search { max-width: 560px; margin-top: 28px; text-align: left; }
.hero-actions { display: flex; gap: 12px; margin-top: 20px; flex-wrap: wrap; }
.hero-cta { min-height: 48px; padding: 12px 28px; font-size: 15px; }
.hero-actions .btn-primary {
  background: linear-gradient(120deg, #7c5cff, #5b8cff);
  color: #fff;
  box-shadow: 0 10px 26px rgba(124, 92, 255, 0.38);
}
.glass-btn {
  background: var(--md-glass);
  backdrop-filter: blur(14px) saturate(1.4);
  -webkit-backdrop-filter: blur(14px) saturate(1.4);
  border: 1px solid color-mix(in srgb, #fff 55%, transparent);
  color: var(--md-on-surface);
}
html.dark .glass-btn { border-color: rgba(255, 255, 255, 0.16); }
.hero-stats {
  display: flex;
  gap: clamp(26px, 5vw, 54px);
  margin-top: 34px;
  padding-top: 22px;
  border-top: 1px solid color-mix(in srgb, var(--md-on-surface) 10%, transparent);
}
.hero-stat dd {
  font-size: clamp(24px, 3vw, 32px);
  font-weight: 900;
  line-height: 1.05;
  letter-spacing: -0.02em;
  color: var(--md-on-surface);
  font-variant-numeric: tabular-nums;
}
.hero-stat dt { margin-top: 4px; font-size: var(--md-type-caption); letter-spacing: 0.16em; color: var(--md-on-surface-variant); }

.hero-panel { display: grid; gap: 16px; min-width: 0; animation: hero-rise 0.7s var(--md-ease-out) 0.12s both; }
.glass-card {
  border-radius: 24px;
  padding: 20px 22px;
  background: color-mix(in srgb, var(--md-surface) 58%, transparent);
  backdrop-filter: blur(18px) saturate(1.5);
  -webkit-backdrop-filter: blur(18px) saturate(1.5);
  border: 1px solid color-mix(in srgb, #fff 60%, transparent);
  box-shadow: inset 0 1px 0 color-mix(in srgb, #fff 70%, transparent), 0 18px 40px rgba(60, 40, 140, 0.16);
  transition: transform var(--md-motion) var(--md-ease-out), box-shadow var(--md-motion);
}
html.dark .glass-card {
  background: rgba(255, 255, 255, 0.06);
  border-color: rgba(255, 255, 255, 0.14);
  box-shadow: inset 0 1px 0 rgba(255,255,255,0.12), 0 18px 40px rgba(0,0,0,0.4);
}
.glass-card.clickable { cursor: pointer; }
.glass-card.clickable:hover { transform: translateY(-4px) rotate(-0.4deg); box-shadow: inset 0 1px 0 color-mix(in srgb, #fff 70%, transparent), 0 26px 52px rgba(60, 40, 140, 0.22); }
.hot-card { transform: rotate(1.2deg); }
.tags-card { transform: rotate(-1deg); }
.tags-card:hover { transform: translateY(-3px) rotate(0deg); }
.glass-card-head {
  display: flex; align-items: center; justify-content: space-between;
  font-size: 13px; font-weight: 800; letter-spacing: 0.1em;
  color: var(--md-on-surface-variant);
}
.glass-badge {
  font-size: 10px; letter-spacing: 0.18em; font-weight: 900; color: #fff;
  background: linear-gradient(120deg, #ff5c5c, #ff5ca8);
  padding: 3px 9px; border-radius: 999px;
}
.hot-card-title {
  margin-top: 12px;
  font-size: 19px; font-weight: 800; line-height: 1.45;
  color: var(--md-on-surface);
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;
}
.hot-card-meta { margin-top: 10px; font-size: 13px; line-height: 1.6; color: var(--md-on-surface-variant); }
.hero-tags { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 14px; }
.hero-tag {
  border: 1px solid color-mix(in srgb, var(--md-primary) 28%, transparent);
  background: color-mix(in srgb, var(--md-primary) 10%, transparent);
  color: var(--md-primary);
  font-family: inherit; font-size: 13px; font-weight: 700;
  min-height: 34px; padding: 6px 14px; border-radius: 999px; cursor: pointer;
  transition: transform var(--md-motion-fast), background-color var(--md-motion-fast);
}
.hero-tag:hover { transform: translateY(-2px); background: color-mix(in srgb, var(--md-primary) 18%, transparent); }
.hero-tag:active { transform: scale(0.96); }

/* ---------- 区块标题：编辑式序号 ---------- */
.section-head-row { display: flex; align-items: center; justify-content: space-between; gap: 16px; }
.section-head-row .section-heading { margin-bottom: 16px; }
.section-index {
  font-size: 12px; font-weight: 900; letter-spacing: 0.14em;
  color: transparent;
  -webkit-text-stroke: 1px color-mix(in srgb, var(--md-primary) 65%, transparent);
  align-self: flex-start; margin-top: 4px;
}
.more-link { font-size: 14px; font-weight: 600; text-decoration: none; white-space: nowrap; }
.shorts-logo { color: #e62117; }
.shorts-row {
  display: flex; gap: 14px; overflow-x: auto;
  padding: 4px 2px 14px; scroll-snap-type: x proximity; scrollbar-width: none;
}
.shorts-row::-webkit-scrollbar { display: none; }
.short-card { flex: none; width: 168px; scroll-snap-align: start; }
.short-skeleton-cover { aspect-ratio: 9 / 16; height: auto; }

/* ---------- 四流 Tab ---------- */
.content-wrapper { display: flex; gap: 28px; align-items: flex-start; }
.articles-section { flex: 1; min-width: 0; }
.flow-head { align-items: baseline; }
.flow-hint { font-size: 13px; color: var(--md-on-surface-variant); white-space: nowrap; }
.flow-tabs {
  position: sticky;
  top: 72px; /* 避开 sticky Header（约60px） */
  z-index: 60;
  padding: 5px;
  overflow-x: auto;
  scrollbar-width: none;
  border-radius: 999px;
  background: var(--md-glass);
  backdrop-filter: blur(18px) saturate(1.5);
  -webkit-backdrop-filter: blur(18px) saturate(1.5);
  border: 1px solid color-mix(in srgb, var(--md-outline-variant) 60%, transparent);
  box-shadow: var(--md-shadow-2);
  margin-bottom: 20px;
}
.flow-tabs::-webkit-scrollbar { display: none; }
.flow-tabs-track {
  position: relative;
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 4px;
  min-width: 420px;
}
.flow-tab-indicator {
  position: absolute;
  top: 0; bottom: 0; left: 0;
  width: calc((100% - 12px) / 4);
  border-radius: 999px;
  background: linear-gradient(120deg, #7c5cff, #5b8cff);
  box-shadow: 0 8px 20px rgba(124, 92, 255, 0.4);
  transform: translateX(calc(var(--tab-index) * (100% + 4px)));
  transition: transform 0.38s cubic-bezier(0.22, 1.2, 0.36, 1);
  pointer-events: none;
}
.flow-tab {
  position: relative;
  z-index: 1;
  min-height: 46px;
  border: none;
  background: transparent;
  border-radius: 999px;
  font-family: inherit;
  font-size: 15px;
  font-weight: 700;
  color: var(--md-on-surface-variant);
  cursor: pointer;
  display: inline-flex; align-items: center; justify-content: center; gap: 7px;
  transition: color 0.25s;
  -webkit-tap-highlight-color: transparent;
  touch-action: manipulation;
}
.flow-tab:hover { color: var(--md-on-surface); }
.flow-tab.active { color: #fff; }
.flow-tab:active { transform: scale(0.97); }
.flow-tab-icon { font-size: 14px; }

.login-banner {
  display: flex; align-items: center; justify-content: space-between;
  gap: 16px; flex-wrap: wrap;
  padding: 16px 20px; margin-bottom: 18px;
  border-radius: 20px;
  font-size: 14px; line-height: 1.6;
  background: linear-gradient(120deg, color-mix(in srgb, #7c5cff 14%, var(--md-surface)), color-mix(in srgb, #00c2ff 12%, var(--md-surface)));
  border: 1px solid color-mix(in srgb, #7c5cff 30%, transparent);
  color: var(--md-on-surface);
}

.flow-body { animation: flow-in 0.35s var(--md-ease-out) both; }
@keyframes flow-in {
  from { opacity: 0; transform: translateY(10px); }
  to { opacity: 1; transform: none; }
}
.articles-list { display: grid; gap: 16px; }
.flow-item {
  position: relative;
  min-width: 0;
  animation: flow-in 0.45s var(--md-ease-out) both;
  animation-delay: calc(var(--i) * 45ms);
}
.reason-chip {
  position: absolute;
  top: -10px; left: 18px; z-index: 2;
  max-width: calc(100% - 36px);
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
  font-size: 12px; font-weight: 800; letter-spacing: 0.02em;
  color: #fff;
  background: linear-gradient(120deg, #7c5cff, #00a8ff);
  padding: 4px 12px; border-radius: 999px;
  box-shadow: 0 6px 16px rgba(124, 92, 255, 0.35);
  pointer-events: none;
}
.hot-chip { background: linear-gradient(120deg, #ff5c5c, #ff8a3d); box-shadow: 0 6px 16px rgba(255, 92, 92, 0.32); }
.follow-chip { background: linear-gradient(120deg, #00b894, #00a8ff); box-shadow: 0 6px 16px rgba(0, 184, 148, 0.3); }
.flow-item :deep(.article-card),
.flow-item :deep(.video-card) { border-radius: 22px; }
.flow-item :deep(.article-card:hover) {
  transform: translateY(-4px);
  border-color: color-mix(in srgb, #7c5cff 45%, transparent);
  box-shadow: 0 20px 42px rgba(80, 60, 180, 0.16);
}
.load-more { display: flex; justify-content: center; margin-top: 24px; }
.flow-end { text-align: center; margin-top: 24px; font-size: 13px; color: var(--md-on-surface-variant); }

/* ---------- 侧栏 ---------- */
.sidebar { width: 300px; flex: none; margin-top: 28px; position: sticky; top: 76px; }
.sidebar-section {
  background: var(--md-surface-container-low);
  border: 1px solid color-mix(in srgb, var(--md-outline-variant) 55%, transparent);
  box-shadow: var(--md-shadow-1);
  padding: 22px;
  border-radius: 24px;
  margin-bottom: 20px;
  transition: transform var(--md-motion) var(--md-ease-out), box-shadow var(--md-motion);
}
.sidebar-section:hover { transform: translateY(-2px); box-shadow: var(--md-shadow-2); }
.sidebar-section h3 { font-size: 16px; font-weight: 800; color: var(--md-on-surface); margin-bottom: 14px; }
.hot-list { list-style: none; }
.hot-list li {
  display: flex; align-items: center; gap: 10px;
  min-height: var(--md-touch);
  padding: 8px; margin: 0 -8px;
  border-radius: var(--md-radius-md);
  border-bottom: 1px dashed color-mix(in srgb, var(--md-outline-variant) 65%, transparent);
  cursor: pointer; font-size: 14px;
  transition: background-color var(--md-motion-fast), transform var(--md-motion-fast);
}
.hot-list li:hover { background: var(--md-state-hover-neutral); transform: translateX(3px); }
.hot-list li:last-child { border-bottom: none; }
.hot-rank {
  flex: none; width: 24px; height: 24px; line-height: 24px; text-align: center;
  border-radius: var(--md-radius-sm);
  background: var(--md-surface-container-highest);
  color: var(--md-on-surface-variant);
  font-size: 12px; font-weight: 800; font-variant-numeric: tabular-nums;
}
.hot-rank.top { color: #fff; box-shadow: var(--md-shadow-1); }
.hot-list li:nth-child(1) .hot-rank { background: linear-gradient(140deg, #e8a13a, #d97b2f); }
.hot-list li:nth-child(2) .hot-rank { background: linear-gradient(140deg, #9aa3b2, #6e7787); }
.hot-list li:nth-child(3) .hot-rank { background: linear-gradient(140deg, #c98a5e, #a96a42); }
.hot-title { flex: 1; min-width: 0; color: var(--md-on-surface); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.hot-list li:hover .hot-title { color: var(--md-primary); }
.hot-views { flex: none; color: var(--md-on-surface-variant); font-size: 12px; }
.hot-empty { color: var(--md-on-surface-variant); font-size: 13px; }
.tag-cloud { display: flex; flex-wrap: wrap; gap: 9px; }
.cloud-tag {
  border: 1px solid color-mix(in srgb, var(--md-outline-variant) 60%, transparent);
  background: var(--md-secondary-container);
  color: var(--md-on-secondary-container);
  min-height: 36px; padding: 6px 14px;
  border-radius: var(--md-radius-full);
  cursor: pointer; font-family: inherit; font-weight: 600;
  display: inline-flex; align-items: center; gap: 6px;
  transition: transform var(--md-motion-fast), box-shadow var(--md-motion-fast);
}
.cloud-tag:hover { transform: translateY(-2px) rotate(-1deg); box-shadow: var(--md-shadow-1); }
.cloud-tag:active { transform: scale(0.96); }
.cloud-count { font-size: 11px; opacity: 0.75; }
.category-list { list-style: none; }
.category-list li { margin-bottom: 4px; }
.category-list li a {
  display: flex; align-items: center;
  min-height: var(--md-touch);
  padding: 8px 12px;
  border-radius: var(--md-radius-md);
  color: var(--md-on-surface);
  text-decoration: none; font-size: 14px; font-weight: 600;
  transition: background-color var(--md-motion-fast), color var(--md-motion-fast), transform var(--md-motion-fast);
}
.category-list li a:hover { background: var(--md-state-hover); color: var(--md-primary); transform: translateX(3px); }
.stats { display: flex; justify-content: space-around; }
.stat-item { text-align: center; }
.stat-value { display: block; font-size: 25px; font-weight: 900; color: var(--md-primary); font-variant-numeric: tabular-nums; }
.stat-label { font-size: 12px; color: var(--md-on-surface-variant); }

@media (max-width: 960px) {
  .hero-inner { grid-template-columns: minmax(0, 1fr); }
  .hero-panel { grid-template-columns: minmax(0, 1fr) minmax(0, 1fr); }
  .content-wrapper { flex-direction: column; }
  .sidebar { width: 100%; margin-top: 8px; position: static; }
}
@media (max-width: 640px) {
  .hero { padding: 26px 20px 24px; border-radius: 26px; }
  .hero-title { font-size: clamp(42px, 13vw, 56px); }
  .hero-panel { grid-template-columns: minmax(0, 1fr); }
  .hot-card, .tags-card { transform: none; }
  .hero-actions .hero-cta { flex: 1 1 auto; padding: 12px 14px; }
  .short-card { width: 132px; }
  .flow-tabs {
    display: flex;
    overflow-x: auto;
    scrollbar-width: none;
    border-radius: 22px;
  }
  .flow-tabs::-webkit-scrollbar { display: none; }
  .flow-tab { flex: 1 0 88px; }
  /* 横滑时指示器宽度按单 Tab 最小宽计算，避免错位 */
  .flow-tabs::-webkit-scrollbar { display: none; }
.flow-tabs-track {
  position: relative;
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 4px;
  min-width: 420px;
}
.flow-tab-indicator { width: 88px; }
  .flow-hint { display: none; }
}
@media (prefers-reduced-motion: reduce) {
  .hero-orb, .live-dot, .hero-copy, .hero-panel, .flow-body, .flow-item { animation: none; }
  .flow-tabs::-webkit-scrollbar { display: none; }
.flow-tabs-track {
  position: relative;
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 4px;
  min-width: 420px;
}
.flow-tab-indicator { transition: none; }
}
</style>
