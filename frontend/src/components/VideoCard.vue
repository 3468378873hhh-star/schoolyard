<template>
  <router-link :to="`/video/${video.id}`" class="video-card" :class="{ short }">
    <div class="video-cover" :style="gradientStyle(video.coverGradient, video.id)">
      <img v-if="!coverFailed" :src="sceneCover" alt="" class="cover-img" loading="lazy" decoding="async" @error="coverFailed = true" />
      <span class="play-icon">▶</span>
      <span v-if="isShort" class="short-badge">Shorts</span>
      <span v-if="durationText" class="duration-badge">{{ durationText }}</span>
    </div>
    <div class="video-info">
      <UserAvatar v-if="!short" :avatar="video.authorAvatar" :name="video.authorName" :size="36" class="author-avatar" @click.stop.prevent="goChannel" />
      <div class="video-text">
        <h3 class="video-title" v-html="titleHtml"></h3>
        <p v-if="!short && video.authorName" class="video-author" @click.stop.prevent="goChannel">{{ video.authorName }}</p>
        <p class="video-meta">
          <span>▶ {{ formatCount(video.viewCount) }} 次观看</span>
          <span v-if="video.likeCount != null"> · ❤ {{ formatCount(video.likeCount) }}</span>
          <span v-if="video.createdAt"> · {{ formatTime(video.createdAt) }}</span>
        </p>
      </div>
    </div>
  </router-link>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import UserAvatar from './UserAvatar.vue'
import { gradientStyle, formatCount, formatTime, formatDuration, highlightKeyword } from '../utils'

const props = defineProps({
  video: { type: Object, required: true },
  short: { type: Boolean, default: false },
  keyword: { type: String, default: '' }
})

const router = useRouter()
const coverFailed = ref(false)
const SCENE_COVERS = ['entertainment', 'music', 'sunset', 'campus', 'sports', 'life', 'coffee', 'library']
const sceneCover = computed(() => `/covers/${SCENE_COVERS[Math.abs(Number(props.video.id) || 0) % SCENE_COVERS.length]}.svg`)
const isShort = computed(() => props.short || props.video.isShort === 1 || props.video.isShort === true)
const durationText = computed(() => formatDuration(props.video.duration))
const titleHtml = computed(() => highlightKeyword(props.video.title || '', props.keyword))

const goChannel = () => {
  if (props.video.authorId) router.push(`/channel/${props.video.authorId}`)
}
</script>

<style scoped>
.video-card {
  display: block;
  cursor: pointer;
  border-radius: var(--md-radius-lg);
  overflow: hidden;
  background: var(--md-surface-container-low);
  transition: transform 0.2s, box-shadow 0.2s;
  text-decoration: none;
  color: inherit;
  -webkit-tap-highlight-color: transparent;
  touch-action: manipulation;
}
/* 封面图与徽标只是装饰，点击穿透到整卡链接 */
.cover-img,
.play-icon,
.short-badge,
.duration-badge {
  pointer-events: none;
}
.video-card:hover {
  transform: translateY(-3px);
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.12);
}
.video-cover {
  position: relative;
  overflow: hidden;
  aspect-ratio: 16 / 9;
  display: flex;
  align-items: center;
  justify-content: center;
}
.video-card.short .video-cover {
  aspect-ratio: 9 / 16;
}
.cover-img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.play-icon {
  position: relative;
  z-index: 1;
  width: 52px;
  height: 52px;
  border-radius: 50%;
  background: rgba(0, 0, 0, 0.45);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  padding-left: 3px;
  transition: transform 0.2s, background 0.2s;
}
.video-card:hover .play-icon {
  transform: scale(1.12);
  background: var(--md-primary);
}
.short-badge {
  position: absolute;
  z-index: 1;
  top: 10px;
  left: 10px;
  background: #e62117;
  color: #fff;
  font-size: 11px;
  font-weight: 700;
  padding: 3px 8px;
  border-radius: 999px;
}
.duration-badge {
  position: absolute;
  z-index: 1;
  right: 10px;
  bottom: 10px;
  background: rgba(0, 0, 0, 0.72);
  color: #fff;
  font-size: 12px;
  padding: 2px 7px;
  border-radius: 6px;
}
.video-info {
  display: flex;
  gap: 10px;
  padding: 12px 14px 14px;
}
.author-avatar {
  margin-top: 2px;
}
.video-text {
  flex: 1;
  min-width: 0;
}
.video-title {
  font-size: 15px;
  line-height: 1.45;
  color: var(--md-on-surface);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  margin-bottom: 4px;
}
.video-author {
  font-size: 13px;
  color: var(--md-on-surface-variant);
  margin-bottom: 2px;
}
.video-author:hover {
  color: var(--md-primary);
}
.video-meta {
  font-size: 12px;
  color: var(--md-on-surface-variant);
}
.video-card.short .video-title {
  font-size: 13px;
}
</style>
