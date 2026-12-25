<template>
  <router-link :to="`/article/${article.id}`" class="article-card" :class="{ featured }">
    <span class="cover-wrap">
      <img v-if="article.coverImage && !coverFailed" :src="resolveMediaUrl(article.coverImage)" :alt="article.title" class="article-cover" loading="lazy" decoding="async" @error="coverFailed = true" />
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
import { gradientStyle, formatCount, formatTime, highlightKeyword, resolveMediaUrl } from '../utils'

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
  display: flex;
  gap: 18px;
  background: var(--md-surface-container-low);
  border: 1px solid color-mix(in srgb, var(--md-outline-variant) 55%, transparent);
  padding: var(--md-space-4);
  border-radius: var(--md-radius-lg);
  cursor: pointer;
  box-shadow: var(--md-shadow-1);
  transition: transform var(--md-motion) var(--md-ease-out), box-shadow var(--md-motion),
    border-color var(--md-motion), background-color var(--md-motion);
  text-decoration: none;
  color: inherit;
  -webkit-tap-highlight-color: transparent;
  touch-action: manipulation;
}
.cover-wrap {
  pointer-events: none;
  flex: none;
  width: 190px;
  height: 128px;
  border-radius: var(--md-radius-md);
  overflow: hidden;
  display: block;
}
.article-card:hover {
  transform: translateY(-3px);
  box-shadow: var(--md-shadow-2);
  border-color: color-mix(in srgb, var(--md-primary) 35%, transparent);
  background: var(--md-surface-container);
}
.article-card:active { transform: translateY(-1px) scale(0.995); }
.article-cover {
  width: 100%;
  height: 100%;
  object-fit: cover;
  /* 封面插画文字在左侧，左对齐裁切保证文字不被裁（v2.5.0） */
  object-position: left center;
  display: block;
  transition: transform var(--md-motion-slow) var(--md-ease-out);
}
.article-card:hover .article-cover { transform: scale(1.05); }
.cover-gradient {
  display: flex;
  align-items: center;
  justify-content: center;
}
.cover-letter {
  font-size: 44px;
  font-weight: 700;
  color: rgba(255, 255, 255, 0.85);
}
.article-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.article-eyebrow {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}
.eyebrow-time {
  font-size: var(--md-type-caption);
  color: var(--md-on-surface-variant);
}
.article-title {
  font-size: 18px;
  font-weight: 700;
  line-height: 1.45;
  color: var(--md-on-surface);
  margin-bottom: 8px;
  transition: color var(--md-motion-fast);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.article-card:hover .article-title { color: var(--md-primary); }
.article-summary {
  color: var(--md-on-surface-variant);
  font-size: var(--md-type-body-md);
  line-height: 1.65;
  margin-bottom: 12px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.article-meta {
  margin-top: auto;
  padding-top: 12px;
  border-top: 1px dashed color-mix(in srgb, var(--md-outline-variant) 70%, transparent);
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px 14px;
  color: var(--md-on-surface-variant);
  font-size: var(--md-type-label);
}
.meta-stats {
  display: inline-flex;
  gap: 14px;
  font-variant-numeric: tabular-nums;
}
.category-chip {
  background: var(--md-primary-container);
  color: var(--md-on-primary-container);
  padding: 3px 11px;
  border-radius: var(--md-radius-full);
  font-size: var(--md-type-caption);
  font-weight: 700;
}
.meta-author {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-weight: 600;
  color: var(--md-on-surface);
  transition: color var(--md-motion-fast);
}
.meta-author:hover {
  color: var(--md-primary);
}
.tag-row {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 10px;
}
.tag-chip {
  font-size: var(--md-type-caption);
  font-weight: 600;
  color: var(--md-primary);
  background: var(--md-state-hover);
  padding: 2px 10px;
  border-radius: var(--md-radius-full);
  transition: background-color var(--md-motion-fast), transform var(--md-motion-fast);
}
.tag-chip:hover { background: var(--md-primary-container); }
.tag-chip:active { transform: scale(0.94); }
.reading-time { white-space: nowrap; }
.article-card.featured .cover-wrap {
  width: 300px;
  height: 190px;
}
.article-card.featured .article-title {
  font-size: 22px;
  -webkit-line-clamp: 3;
}
.article-card.featured .article-summary { -webkit-line-clamp: 3; }
@media (max-width: 640px) {
  .article-card.featured .cover-wrap {
    width: 100%;
    height: 210px;
  }
  .article-card.featured .article-title { font-size: 20px; }
  .article-card {
    flex-direction: column;
    gap: 12px;
  }
  .cover-wrap {
    width: 100%;
    height: 168px;
  }
}
</style>
