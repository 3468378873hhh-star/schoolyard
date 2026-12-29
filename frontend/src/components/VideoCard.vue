<template>
  <router-link :to="`/video/${video.id}`" class="video-card" :class="{ short }">
    <div class="video-cover" :style="gradientStyle(video.coverGradient, video.id)">
      <img v-if="!coverFailed" :src="sceneCover" alt="" class="cover-img" loading="eager" decoding="async" @error="coverFailed = true" />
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
import { gradientStyle, formatCount, formatTime, formatDuration, highlightKeyword, videoCover } from '../utils'

const props = defineProps({
  video: { type: Object, required: true },
  short: { type: Boolean, default: false },
  keyword: { type: String, default: '' }
})

const router = useRouter()
const coverFailed = ref(false)
const SCENE_COVERS = ['campus-life', 'coding-playlist', 'sunset-collection', 'night-run', 'canteen-review', 'library-seat', 'weekend-routes', 'campus-cat']
const sceneCover = computed(() => videoCover(props.video) || `/covers/articles/${SCENE_COVERS[Math.abs(Number(props.video.id) || 0) % SCENE_COVERS.length]}.jpg`)
const isShort = computed(() => props.short || props.video.isShort === 1 || props.video.isShort === true)
const durationText = computed(() => formatDuration(props.video.duration))
const titleHtml = computed(() => highlightKeyword(props.video.title || '', props.keyword))

const goChannel = () => {
  if (props.video.authorId) router.push(`/channel/${props.video.authorId}`)
}
</script>

<style scoped>

.video-card {
  display: block; height: 100%; cursor: pointer; border-radius: 24px; overflow: hidden;
  background: var(--v3-card); border: 1px solid var(--v3-line);
  transition: transform var(--md-motion) var(--md-ease-out), box-shadow var(--md-motion), border-color var(--md-motion);
  text-decoration: none; color: inherit;
  -webkit-tap-highlight-color: transparent; touch-action: manipulation;
}
.cover-img, .play-icon, .short-badge, .duration-badge { pointer-events: none; }
.video-card:hover { transform: translateY(-4px); box-shadow: var(--md-shadow-2); border-color: var(--v3-ink); }
.video-card:active { transform: translateY(-1px) scale(0.99); }
.video-cover { position: relative; overflow: hidden; aspect-ratio: 16 / 9; display: flex; align-items: center; justify-content: center; background: var(--v3-soft); }
.video-card.short .video-cover { aspect-ratio: 9 / 16; }
.video-card.short .cover-img { object-position: 82% center; }
.cover-img { position: absolute; inset: 0; width: 100%; height: 100%; object-fit: cover; transition: transform 0.6s var(--md-ease-out); }
.video-card:hover .cover-img { transform: scale(1.05); }
.video-cover::after {
  content: ''; position: absolute; inset: auto 0 0; height: 45%;
  background: linear-gradient(180deg, transparent, rgba(10,10,10,0.38)); pointer-events: none;
}
.play-icon {
  position: relative; z-index: 1; width: 52px; height: 52px; border-radius: 50%;
  background: rgba(17,17,16,0.55); backdrop-filter: blur(6px); -webkit-backdrop-filter: blur(6px);
  border: 1px solid rgba(255,255,255,0.5); color: #fff;
  display: flex; align-items: center; justify-content: center; font-size: 19px; padding-left: 3px;
  transition: transform var(--md-motion) var(--md-ease-out), background-color var(--md-motion), color var(--md-motion);
}
.video-card:hover .play-icon { transform: scale(1.12); background: var(--v3-accent); color: #111110; border-color: var(--v3-accent); }
.short-badge {
  position: absolute; z-index: 1; top: 10px; left: 10px;
  background: var(--v3-accent); color: #111110;
  font-family: var(--md-font-mono); font-size: 10px; font-weight: 800; letter-spacing: 0.1em; text-transform: uppercase;
  padding: 4px 10px; border-radius: 999px;
}
.duration-badge {
  position: absolute; z-index: 1; right: 10px; bottom: 10px;
  background: rgba(17,17,16,0.72); color: #fff;
  font-family: var(--md-font-mono); font-size: 11px; font-weight: 700; font-variant-numeric: tabular-nums;
  padding: 3px 9px; border-radius: 999px;
}
.video-info { display: flex; gap: 10px; padding: 15px 16px 17px; }
.author-avatar { margin-top: 2px; }
.video-text { flex: 1; min-width: 0; }
.video-title {
  font-size: 16px; font-weight: 800; letter-spacing: -0.01em; line-height: 1.45; color: var(--v3-ink);
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; margin-bottom: 5px;
  background-image: linear-gradient(var(--v3-accent), var(--v3-accent));
  background-repeat: no-repeat; background-position: 0 100%; background-size: 0% 3px;
  transition: background-size 0.45s var(--md-ease-out);
}
.video-card:hover .video-title { background-size: 100% 3px; }
.video-author { font-size: 13px; font-weight: 700; color: var(--v3-ink); margin-bottom: 2px; }
.video-author:hover { text-decoration: underline; text-underline-offset: 3px; }
.video-meta { font-family: var(--md-font-mono); font-size: 11.5px; letter-spacing: 0.04em; color: var(--v3-muted); font-variant-numeric: tabular-nums; }
.video-card.short .video-title { font-size: 13.5px; }
.video-card.short .video-info { padding: 11px 13px 13px; }

</style>
