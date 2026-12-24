<template>
  <router-link :to="`/article/${article.id}`" class="article-card">
    <img v-if="article.coverImage && !coverFailed" :src="article.coverImage" :alt="article.title" class="article-cover" loading="lazy" decoding="async" @error="coverFailed = true" />
    <div v-else class="article-cover cover-gradient" :style="gradientStyle(article.coverGradient, article.id)">
      <span class="cover-letter">{{ (article.title || '文').charAt(0) }}</span>
    </div>
    <div class="article-info">
      <h3 class="article-title" v-html="titleHtml"></h3>
      <p v-if="summary" class="article-summary" v-html="summaryHtml"></p>
      <div class="article-meta">
        <span v-if="categoryName" class="category-chip">{{ categoryName }}</span>
        <span v-if="article.authorName" class="meta-author" @click.stop.prevent="goChannel">
          <UserAvatar :avatar="article.authorAvatar" :name="article.authorName" :size="20" />
          {{ article.authorName }}
        </span>
        <span>👁 {{ formatCount(article.viewCount) }}</span>
        <span>❤ {{ formatCount(article.likeCount) }}</span>
        <span>💬 {{ formatCount(article.commentCount) }}</span>
        <span v-if="article.createdAt">{{ formatTime(article.createdAt) }}</span>
      </div>
    </div>
  </router-link>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { useRouter } from 'vue-router'
import UserAvatar from './UserAvatar.vue'
import { gradientStyle, formatCount, formatTime, highlightKeyword } from '../utils'

const props = defineProps({
  article: { type: Object, required: true },
  categoryName: { type: String, default: '' },
  keyword: { type: String, default: '' }
})

const router = useRouter()
const coverFailed = ref(false)
watch(() => props.article.coverImage, () => { coverFailed.value = false })
const summary = computed(() => props.article.summary || props.article.description || '')
const titleHtml = computed(() => highlightKeyword(props.article.title || '', props.keyword))
const summaryHtml = computed(() => highlightKeyword(summary.value, props.keyword))

const goChannel = () => {
  if (props.article.authorId) router.push(`/channel/${props.article.authorId}`)
}
</script>

<style scoped>
.article-card {
  display: flex;
  gap: 18px;
  background: var(--md-surface-container-low);
  padding: 16px;
  border-radius: var(--md-radius-lg);
  cursor: pointer;
  transition: transform 0.2s, box-shadow 0.2s;
  text-decoration: none;
  color: inherit;
  -webkit-tap-highlight-color: transparent;
  touch-action: manipulation;
}
.article-cover {
  pointer-events: none;
}
.article-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.1);
}
.article-cover {
  width: 190px;
  height: 128px;
  object-fit: cover;
  border-radius: var(--md-radius-md);
  flex: none;
}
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
.article-title {
  font-size: 18px;
  line-height: 1.45;
  color: var(--md-on-surface);
  margin-bottom: 8px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.article-summary {
  color: var(--md-on-surface-variant);
  font-size: 14px;
  line-height: 1.6;
  margin-bottom: 12px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.article-meta {
  margin-top: auto;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 14px;
  color: var(--md-on-surface-variant);
  font-size: 13px;
}
.category-chip {
  background: var(--md-secondary-container);
  color: var(--md-on-secondary-container);
  padding: 3px 11px;
  border-radius: 999px;
  font-size: 12px;
}
.meta-author {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.meta-author:hover {
  color: var(--md-primary);
}
@media (max-width: 640px) {
  .article-card {
    flex-direction: column;
    gap: 12px;
  }
  .article-cover {
    width: 100%;
    height: 160px;
  }
}
</style>
