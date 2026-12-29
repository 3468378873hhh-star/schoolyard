<template>
  <router-link :to="`/article/${article.id}`" class="article-card" :class="{ featured }">
    <span class="cover-wrap">
      <img v-if="articleCover(article) && !coverFailed" :src="resolveMediaUrl(articleCover(article))" :alt="article.title" class="article-cover" loading="lazy" decoding="async" @error="coverFailed = true" />
      <span v-else class="article-cover cover-gradient" :style="gradientStyle(article.coverGradient, article.id)">
        <span class="cover-letter">{{ (article.title || '文').charAt(0) }}</span>
      </span>
    </span>
    <div class="article-info">
      <div v-if="categoryName || article.createdAt" class="article-eyebrow">
        <span v-if="categoryName" class="category-chip">{{ categoryName }}</span>
        <span v-if="article.createdAt" class="eyebrow-time">{{ formatTime(article.createdAt) }}</span>
      </div>
      <h3 class="article-title" v-html="titleHtml"></h3>
      <p v-if="summary" class="article-summary" v-html="summaryHtml"></p>
      <div v-if="tagList.length" class="tag-row">
        <span
          v-for="tag in tagList"
          :key="tag"
          class="tag-chip"
          role="link"
          :aria-label="`查看标签 ${tag} 的内容`"
          @click.stop.prevent="goTag(tag)"
        >#{{ tag }}</span>
      </div>
      <div class="article-meta">
        <span v-if="article.authorName" class="meta-author" @click.stop.prevent="goChannel">
          <UserAvatar :avatar="article.authorAvatar" :name="article.authorName" :size="22" />
          {{ article.authorName }}
        </span>
        <span class="meta-stats">
          <span>👁 {{ formatCount(article.viewCount) }}</span>
          <span>❤ {{ formatCount(article.likeCount) }}</span>
          <span v-if="article.favoriteCount != null">⭐ {{ formatCount(article.favoriteCount) }}</span>
          <span>💬 {{ formatCount(article.commentCount) }}</span>
          <span class="reading-time">📖 约 {{ readingMinutes }} 分钟</span>
        </span>
      </div>
    </div>
  </router-link>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { useRouter } from 'vue-router'
import UserAvatar from './UserAvatar.vue'
import { gradientStyle, formatCount, formatTime, highlightKeyword, resolveMediaUrl, articleCover } from '../utils'

const props = defineProps({
  article: { type: Object, required: true },
  categoryName: { type: String, default: '' },
  keyword: { type: String, default: '' },
  // 精选大卡（v2.7.0 借 Aurora 杂志网格克制版：仅信息流首条放大封面与标题）
  featured: { type: Boolean, default: false }
})

const router = useRouter()
const coverFailed = ref(false)
watch(() => props.article.coverImage, () => { coverFailed.value = false })
const summary = computed(() => props.article.summary || props.article.description || '')
const titleHtml = computed(() => highlightKeyword(props.article.title || '', props.keyword))
const summaryHtml = computed(() => highlightKeyword(summary.value, props.keyword))

const tagList = computed(() =>
  Array.isArray(props.article.tags) ? props.article.tags.slice(0, 3) : []
)
const readingMinutes = computed(() => {
  const m = Number(props.article.readingMinutes)
  if (m > 0) return m
  const chars = String(summary.value || '').length
  return Math.max(1, Math.ceil(chars / 400))
})
const goTag = (tag) => {
  router.push({ path: '/search', query: { keyword: tag } })
}
const goChannel = () => {
  if (props.article.authorId) router.push(`/channel/${props.article.authorId}`)
}
</script>

<style scoped>

.article-card {
  display: flex; gap: 20px; height: 100%;
  background: var(--v3-card); border: 1px solid var(--v3-line);
  padding: 16px; border-radius: 24px; cursor: pointer;
  transition: transform var(--md-motion) var(--md-ease-out), box-shadow var(--md-motion), border-color var(--md-motion);
  text-decoration: none; color: inherit;
  -webkit-tap-highlight-color: transparent; touch-action: manipulation;
}
.article-card:hover { transform: translateY(-4px); box-shadow: var(--md-shadow-2); border-color: var(--v3-ink); }
.article-card:active { transform: translateY(-1px) scale(0.995); }
.cover-wrap { pointer-events: none; flex: none; width: 200px; height: 140px; border-radius: 16px; overflow: hidden; display: block; background: var(--v3-soft); }
.article-cover { width: 100%; height: 100%; object-fit: cover; object-position: left center; display: block; transition: transform 0.6s var(--md-ease-out); }
.article-card:hover .article-cover { transform: scale(1.05); }
.cover-gradient { display: flex; align-items: center; justify-content: center; }
.cover-letter { font-size: 44px; font-weight: 900; color: rgba(255,255,255,0.9); }
.article-info { flex: 1; min-width: 0; display: flex; flex-direction: column; padding: 4px 4px 4px 0; }
.article-eyebrow { display: flex; align-items: center; gap: 10px; margin-bottom: 9px; }
.eyebrow-time { font-family: var(--md-font-mono); font-size: 11px; letter-spacing: 0.1em; text-transform: uppercase; color: var(--v3-muted); }
.category-chip {
  background: var(--v3-ink); color: var(--v3-bg);
  padding: 3px 12px; border-radius: 999px; font-size: 12px; font-weight: 800;
}
html.dark .category-chip { background: var(--v3-accent); color: #111110; }
.article-title {
  font-size: 19px; font-weight: 900; letter-spacing: -0.015em; line-height: 1.4;
  color: var(--v3-ink); margin-bottom: 8px;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;
  background-image: linear-gradient(var(--v3-accent), var(--v3-accent));
  background-repeat: no-repeat; background-position: 0 100%; background-size: 0% 3px;
  transition: background-size 0.45s var(--md-ease-out);
}
.article-card:hover .article-title { background-size: 100% 3px; }
.article-summary {
  color: var(--v3-muted); font-size: 14px; line-height: 1.75; margin-bottom: 12px;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;
}
.tag-row { display: flex; flex-wrap: wrap; gap: 6px; margin-bottom: 10px; }
.tag-row .tag-chip { min-height: 26px; font-size: 12px; }
.article-meta {
  margin-top: auto; padding-top: 12px; border-top: 1px solid var(--v3-line);
  display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 8px 14px;
  color: var(--v3-muted); font-family: var(--md-font-mono); font-size: 11.5px; letter-spacing: 0.04em;
}
.meta-stats { display: inline-flex; gap: 13px; font-variant-numeric: tabular-nums; flex-wrap: wrap; }
.meta-author { display: inline-flex; align-items: center; gap: 7px; font-weight: 700; color: var(--v3-ink); font-family: var(--md-font); font-size: 13px; }
.meta-author:hover { text-decoration: underline; text-underline-offset: 3px; }
.reading-time { white-space: nowrap; }
.article-card.featured .cover-wrap { width: 320px; height: 210px; }
.article-card.featured .article-title { font-size: 24px; -webkit-line-clamp: 3; }
.article-card.featured .article-summary { -webkit-line-clamp: 3; }
@media (max-width: 640px) {
  .article-card { flex-direction: column; gap: 14px; padding: 14px; }
  .cover-wrap, .article-card.featured .cover-wrap { width: 100%; height: 190px; }
  .article-card.featured .article-title { font-size: 21px; }
}

</style>
