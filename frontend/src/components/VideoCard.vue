<template>
  <router-link :to="`/video/${video.id}`" class="video-card" :class="{ short }">
    <div class="video-cover" :style="gradientStyle(video.coverGradient, video.id)">
      <img v-if="!coverFailed" :src="sceneCover" alt="" class="cover-img" loading="lazy" decoding="async" @error="coverFailed = true" />
      <span class="play-icon">▶</span>
      <span v-if="isShort" class="short-badge">⚡ Shorts</span>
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
  border: 1px solid color-mix(in srgb, var(--md-outline-variant) 55%, transparent);
  box-shadow: var(--md-shadow-1);
  transition: transform var(--md-motion) var(--md-ease-out), box-shadow var(--md-motion),
    border-color var(--md-motion);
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
  box-shadow: var(--md-shadow-2);
  border-color: color-mix(in srgb, var(--md-primary) 35%, transparent);
}
.video-card:active { transform: translateY(-1px) scale(0.99); }
.video-cover {
  position: relative;
  overflow: hidden;
  aspect-ratio: 16 / 9;
  display: flex;
  align-items: center;
  justify-content: center;
}
.video-card.short {
  border-radius: var(--md-radius-xl);
  border-color: color-mix(in srgb, #e62117 32%, transparent);
}
.video-card.short .video-cover {
  aspect-ratio: 9 / 16;
}
/* Shorts 竖卡裁横图：取右侧场景区，避开左侧文字残字（v2.5.0） */
.video-card.short .cover-img {
  object-position: 82% center;
}
.video-card.short .video-info {
  padding: 10px 12px 12px;
  background: linear-gradient(180deg, transparent, color-mix(in srgb, #e62117 7%, transparent));
}
.cover-img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform var(--md-motion-slow) var(--md-ease-out);
}
.video-card:hover .cover-img { transform: scale(1.06); }
/* 封面底部渐隐，徽标/标题更易读 */
.video-cover::after {
  content: '';
  position: absolute;
  inset: auto 0 0;
  height: 45%;
  background: linear-gradient(180deg, transparent, rgba(20, 10, 40, 0.38));
  pointer-events: none;
}
.play-icon {
  position: relative;
  z-index: 1;
  width: 52px;
  height: 52px;
  border-radius: 50%;
  background: rgba(20, 10, 40, 0.42);
  backdrop-filter: blur(6px);
  -webkit-backdrop-filter: blur(6px);
  border: 1px solid rgba(255, 255, 255, 0.45);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  padding-left: 3px;
  opacity: 0.92;
  transition: transform var(--md-motion) var(--md-ease-out), background-color var(--md-motion), opacity var(--md-motion);
}
.video-card:hover .play-icon {
  transform: scale(1.14);
  background: var(--md-primary);
  color: var(--md-on-primary);
  opacity: 1;
  box-shadow: var(--md-shadow-glow);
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
  letter-spacing: 0.04em;
  padding: 3px 9px;
  border-radius: var(--md-radius-full);
  box-shadow: var(--md-shadow-1);
}
.duration-badge {
  position: absolute;
  z-index: 1;
  right: 10px;
  bottom: 10px;
  background: rgba(20, 10, 40, 0.66);
  backdrop-filter: blur(6px);
  -webkit-backdrop-filter: blur(6px);
  color: #fff;
  font-size: 12px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  padding: 2px 8px;
  border-radius: var(--md-radius-sm);
}
.video-info {
  display: flex;
  gap: 10px;
  padding: 14px 14px 16px;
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
  font-weight: 700;
  line-height: 1.45;
  transition: color var(--md-motion-fast);
  color: var(--md-on-surface);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  margin-bottom: 4px;
}
.video-card:hover .video-title { color: var(--md-primary); }
.video-author {
  font-size: var(--md-type-label);
  font-weight: 600;
  color: var(--md-on-surface-variant);
  margin-bottom: 2px;
  transition: color var(--md-motion-fast);
}
.video-author:hover {
  color: var(--md-primary);
}
.video-meta {
  font-size: var(--md-type-caption);
  color: var(--md-on-surface-variant);
  font-variant-numeric: tabular-nums;
}
.video-card.short .video-title {
  font-size: 13px;
}
</style>
