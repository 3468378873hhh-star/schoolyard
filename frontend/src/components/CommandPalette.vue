<template>
  <div v-if="open" class="palette-mask" @mousedown.self="close">
    <div
      class="palette"
      role="dialog"
      aria-modal="true"
      aria-label="命令面板搜索"
    >
      <div class="palette-head">
        <span class="palette-icon" aria-hidden="true">🔍</span>
        <input
          ref="inputRef"
          v-model="keyword"
          type="text"
          class="palette-input"
          placeholder="搜索文章、视频、标签、用户…（支持拼音，如 xy）"
          autocomplete="off"
          @input="onInput"
          @keydown="onKeydown"
        />
        <button class="palette-close" aria-label="关闭搜索" @click="close">✕</button>
      </div>

      <div class="palette-body" ref="bodyRef">
        <!-- 空关键词：最近搜索 + 热门词 -->
        <template v-if="!keyword.trim()">
          <div v-if="recent.length" class="palette-group">
            <div class="palette-group-head">
              <span>最近搜索</span>
              <button class="palette-clear" @click="clearRecent">清空</button>
            </div>
            <button
              v-for="(word, i) in recent"
              :key="`recent-${word}`"
              class="palette-item"
              :class="{ active: flatIndex('recent', i) === activeIndex }"
              @mouseenter="activeIndex = flatIndex('recent', i)"
              @click="goSearch(word)"
            >
              <span class="item-icon">🕘</span><span class="item-title">{{ word }}</span>
            </button>
          </div>
          <div v-if="hotWords.length" class="palette-group">
            <div class="palette-group-head"><span>热门搜索</span></div>
            <div class="hot-row">
              <button
                v-for="word in hotWords"
                :key="`hot-${word}`"
                class="hot-chip"
                @click="goSearch(word)"
              >
                🔥 {{ word }}
              </button>
            </div>
          </div>
          <p v-if="!recent.length && !hotWords.length" class="palette-empty">
            输入关键词开始搜索，支持中文、拼音首字母与全拼。
          </p>
        </template>

        <!-- 搜索中骨架 -->
        <div v-else-if="loading" class="palette-skeleton" aria-label="搜索中">
          <div v-for="n in 4" :key="n" class="skeleton-line"></div>
        </div>

        <!-- 分组结果 -->
        <template v-else-if="hasResults">
          <div v-for="group in groups" :key="group.key" class="palette-group">
            <div class="palette-group-head"><span>{{ group.label }}</span></div>
            <button
              v-for="(item, i) in group.items"
              :key="`${group.key}-${item.id}`"
              class="palette-item"
              :class="{ active: flatIndex(group.key, i) === activeIndex }"
              @mouseenter="activeIndex = flatIndex(group.key, i)"
              @click="openItem(group.key, item)"
            >
              <span class="item-icon">{{ group.icon }}</span>
              <span class="item-main">
                <span class="item-title" v-html="highlightKeyword(item.title, keyword.trim())"></span>
                <span v-if="item.sub" class="item-sub">{{ item.sub }}</span>
              </span>
            </button>
          </div>
        </template>

        <p v-else class="palette-empty">
          没有找到「{{ keyword.trim() }}」相关内容，按回车去搜索中心看看。
        </p>
      </div>

      <div class="palette-foot">
        <span>↑↓ 选择</span><span>回车打开</span><span>Esc 关闭</span>
        <span class="palette-foot-right">Ctrl / ⌘ + K 随时唤起</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch, nextTick, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { searchAll, getHotSearches } from '../api/social'
import { debounce, highlightKeyword } from '../utils'

/**
 * 命令面板搜索（v2.7.0，借 Halo / VitePress / shadcn-vue 的命令面板形态原创实现）：
 * Ctrl/Cmd+K 唤起（App.vue 监听并懒加载本组件，不进首屏包），
 * 移动端为全屏 sheet；分组文章/视频/标签/用户（复用 BM25+拼音搜索接口），
 * 高亮、键盘上下+回车、最近搜索 localStorage、热门词。
 * 与现有 SearchBox 并存：SearchBox 是页面内搜索框，本面板是全局快速跳转。
 */
const props = defineProps({
  open: { type: Boolean, default: false }
})
const emit = defineEmits(['close'])

const router = useRouter()
const keyword = ref('')
const loading = ref(false)
const results = ref({ articles: [], videos: [], tags: [], users: [] })
const recent = ref([])
const hotWords = ref([])
const activeIndex = ref(-1)
const inputRef = ref(null)
const bodyRef = ref(null)
let searchSeq = 0
let lastFocused = null

const RECENT_KEY = 'campus-blog-recent-searches'

const loadRecent = () => {
  try {
    const raw = JSON.parse(localStorage.getItem(RECENT_KEY) || '[]')
    recent.value = Array.isArray(raw) ? raw.filter((w) => typeof w === 'string').slice(0, 8) : []
  } catch {
    recent.value = []
  }
}

const saveRecent = (word) => {
  const w = String(word || '').trim()
  if (!w) return
  recent.value = [w, ...recent.value.filter((x) => x !== w)].slice(0, 8)
  try {
    localStorage.setItem(RECENT_KEY, JSON.stringify(recent.value))
  } catch { /* 隐私模式忽略 */ }
}

const clearRecent = () => {
  recent.value = []
  try {
    localStorage.removeItem(RECENT_KEY)
  } catch { /* 忽略 */ }
  activeIndex.value = -1
}

const loadHot = async () => {
  if (hotWords.value.length) return
  try {
    const res = await getHotSearches()
    if (res.success && Array.isArray(res.data)) {
      hotWords.value = res.data.map((d) => d.keyword).filter(Boolean).slice(0, 8)
    }
  } catch { /* 热门词失败不影响搜索 */ }
}

const groups = computed(() => {
  const list = []
  if (results.value.articles.length) {
    list.push({
      key: 'articles', label: '文章', icon: '📝',
      items: results.value.articles.map((a) => ({
        id: a.id, title: a.title || '', sub: a.authorName ? `作者 ${a.authorName}` : ''
      }))
    })
  }
  if (results.value.videos.length) {
    list.push({
      key: 'videos', label: '视频', icon: '🎬',
      items: results.value.videos.map((v) => ({
        id: v.id, title: v.title || '', sub: v.authorName ? `作者 ${v.authorName}` : ''
      }))
    })
  }
  if (results.value.tags.length) {
    list.push({
      key: 'tags', label: '标签', icon: '🏷️',
      items: results.value.tags.map((t) => ({ id: t.id, title: t.name || '', sub: '' }))
    })
  }
  if (results.value.users.length) {
    list.push({
      key: 'users', label: '用户', icon: '👤',
      items: results.value.users.map((u) => ({
        id: u.id, title: u.nickname || u.username || '', sub: u.username ? `@${u.username}` : ''
      }))
    })
  }
  return list
})

const hasResults = computed(() => groups.value.length > 0)

// 扁平化可选项（键盘导航）：无关键词时为最近搜索，有关键词时为分组结果
const flatItems = computed(() => {
  if (!keyword.value.trim()) {
    return recent.value.map((word) => ({ kind: 'recent', word }))
  }
  const flat = []
  for (const group of groups.value) {
    for (const item of group.items) flat.push({ kind: group.key, item })
  }
  return flat
})

const flatIndex = (key, i) => {
  if (key === 'recent') return i
  let offset = 0
  for (const group of groups.value) {
    if (group.key === key) return offset + i
    offset += group.items.length
  }
  return -1
}

const fetchResults = debounce(async (q) => {
  const seq = ++searchSeq
  if (!q.trim()) {
    results.value = { articles: [], videos: [], tags: [], users: [] }
    loading.value = false
    return
  }
  loading.value = true
  try {
    const res = await searchAll({ keyword: q.trim(), page: 1, size: 5 })
    if (seq !== searchSeq || keyword.value.trim() !== q.trim()) return
    const data = res.success ? res.data || {} : {}
    results.value = {
      articles: data.articles || [],
      videos: data.videos || [],
      tags: data.tags || [],
      users: data.users || []
    }
    activeIndex.value = flatItems.value.length ? 0 : -1
  } catch {
    if (seq !== searchSeq) return
    results.value = { articles: [], videos: [], tags: [], users: [] }
    activeIndex.value = -1
  } finally {
    if (seq === searchSeq) loading.value = false
  }
}, 250)

const onInput = () => {
  activeIndex.value = -1
  fetchResults(keyword.value)
}

const scrollActiveIntoView = async () => {
  await nextTick()
  bodyRef.value?.querySelector('.palette-item.active')
    ?.scrollIntoView({ block: 'nearest' })
}

const onKeydown = (e) => {
  if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
    e.preventDefault()
    const total = flatItems.value.length
    if (!total) return
    const delta = e.key === 'ArrowDown' ? 1 : -1
    activeIndex.value = (activeIndex.value + delta + total) % total
    scrollActiveIntoView()
  } else if (e.key === 'Enter') {
    e.preventDefault()
    const current = flatItems.value[activeIndex.value]
    if (current?.kind === 'recent') {
      goSearch(current.word)
    } else if (current) {
      openItem(current.kind, current.item)
    } else if (keyword.value.trim()) {
      goSearch(keyword.value.trim())
    }
  } else if (e.key === 'Escape') {
    e.preventDefault()
    close()
  }
}

const goSearch = (word) => {
  saveRecent(word)
  close()
  router.push({ path: '/search', query: { keyword: word } })
}

const openItem = (kind, item) => {
  saveRecent(keyword.value.trim() || item.title)
  close()
  if (kind === 'articles') router.push(`/article/${item.id}`)
  else if (kind === 'videos') router.push(`/video/${item.id}`)
  else if (kind === 'users') router.push(`/channel/${item.id}`)
  else if (kind === 'tags') router.push({ path: '/search', query: { keyword: item.title } })
}

const close = () => {
  emit('close')
}

watch(() => props.open, async (isOpen) => {
  if (isOpen) {
    lastFocused = document.activeElement
    loadRecent()
    loadHot()
    keyword.value = ''
    results.value = { articles: [], videos: [], tags: [], users: [] }
    activeIndex.value = recent.value.length ? 0 : -1
    document.body.style.overflow = 'hidden'
    await nextTick()
    inputRef.value?.focus()
    // v3.1.0：懒加载挂载时 watch 曾错过 open 变化，immediate + 延时重试确保聚焦
    setTimeout(() => inputRef.value?.focus(), 60)
  } else {
    document.body.style.overflow = ''
    if (lastFocused && typeof lastFocused.focus === 'function') lastFocused.focus()
    lastFocused = null
  }
}, { immediate: true })

const onGlobalKey = (e) => {
  if (props.open && e.key === 'Escape') close()
}
onMounted(() => document.addEventListener('keydown', onGlobalKey))
onUnmounted(() => {
  document.removeEventListener('keydown', onGlobalKey)
  document.body.style.overflow = ''
})
</script>

<style scoped>
.palette-mask {
  position: fixed;
  inset: 0;
  z-index: 1200;
  background: rgba(10, 10, 10, 0.45);
  backdrop-filter: blur(6px);
  -webkit-backdrop-filter: blur(6px);
  display: flex;
  align-items: flex-start;
  justify-content: center;
  padding: 10vh 16px 16px;
  animation: card-in var(--md-motion) var(--md-ease-out) both;
}
.palette {
  width: min(640px, 100%);
  max-height: 76vh;
  display: flex;
  flex-direction: column;
  background: var(--md-surface-container-lowest);
  border: 1px solid var(--md-outline-variant);
  border-radius: var(--md-radius-xl);
  box-shadow: var(--md-shadow-3);
  overflow: hidden;
}
.palette-head {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px 8px 18px;
  border-bottom: 1px solid var(--md-outline-variant);
}
.palette-icon { font-size: 17px; flex: none; }
.palette-input {
  flex: 1;
  min-width: 0;
  border: none;
  outline: none;
  background: transparent;
  font-size: 16px;
  color: var(--md-on-surface);
  min-height: var(--md-touch);
  font-family: inherit;
}
.palette-input::placeholder { color: var(--md-on-surface-variant); }
.palette-close {
  flex: none;
  width: var(--md-touch);
  height: var(--md-touch);
  border: none;
  border-radius: 50%;
  background: transparent;
  color: var(--md-on-surface-variant);
  font-size: 16px;
  cursor: pointer;
}
.palette-close:active { background: var(--md-state-press); transform: scale(0.94); }
.palette-body {
  overflow-y: auto;
  padding: 10px;
  -webkit-overflow-scrolling: touch;
}
.palette-group { margin-bottom: 8px; }
.palette-group-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 12px 4px;
  font-size: var(--md-type-caption);
  font-weight: 700;
  letter-spacing: 0.06em;
  color: var(--md-on-surface-variant);
}
.palette-clear {
  border: none;
  background: transparent;
  color: var(--md-primary);
  font-size: var(--md-type-caption);
  cursor: pointer;
  font-family: inherit;
  padding: 4px 6px;
}
.palette-item {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  text-align: left;
  border: none;
  background: transparent;
  border-radius: var(--md-radius-md);
  padding: 10px 12px;
  min-height: var(--md-touch);
  cursor: pointer;
  font-family: inherit;
  color: var(--md-on-surface);
  transition: background-color var(--md-motion-fast);
}
.palette-item.active { background: var(--md-primary-container); }
.palette-item:active { background: var(--md-state-press); }
.item-icon { flex: none; font-size: 16px; }
.item-main { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 2px; }
.item-title {
  font-size: 15px;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.item-sub { font-size: var(--md-type-caption); color: var(--md-on-surface-variant); }
.hot-row { display: flex; flex-wrap: wrap; gap: 8px; padding: 6px 12px 10px; }
.hot-chip {
  border: 1px solid var(--md-outline-variant);
  background: var(--md-surface-container-low);
  color: var(--md-on-surface);
  border-radius: var(--md-radius-full);
  padding: 8px 14px;
  min-height: 40px;
  font-size: 14px;
  cursor: pointer;
  font-family: inherit;
  transition: background-color var(--md-motion-fast), transform var(--md-motion-fast);
}
.hot-chip:active { transform: scale(0.95); background: var(--md-state-press); }
.palette-empty {
  padding: 28px 16px;
  text-align: center;
  color: var(--md-on-surface-variant);
  font-size: 14px;
  line-height: 1.7;
}
.palette-skeleton { padding: 14px 12px; display: grid; gap: 14px; }
.palette-foot {
  display: flex;
  gap: 16px;
  padding: 10px 18px;
  border-top: 1px solid var(--md-outline-variant);
  font-size: var(--md-type-caption);
  color: var(--md-on-surface-variant);
}
.palette-foot-right { margin-left: auto; }
/* 移动端全屏 sheet */
@media (max-width: 640px) {
  .palette-mask { padding: 0; align-items: stretch; }
  .palette {
    width: 100%;
    max-height: none;
    height: 100dvh;
    border-radius: 0;
    border: none;
  }
  .palette-foot { display: none; }
}
</style>
