<template>
  <span class="user-avatar" :style="{ width: size + 'px', height: size + 'px', fontSize: Math.max(12, size * 0.42) + 'px', background: nameColor(name) }">
    <img v-if="src && !failed" :src="src" :alt="name || '用户头像'" loading="lazy" decoding="async" @error="failed = true" />
    <span v-else class="avatar-initial">{{ initial }}</span>
  </span>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { avatarUrl, nameColor } from '../utils/index.ts'

const props = defineProps({
  avatar: { type: String, default: '' },
  name: { type: String, default: '' },
  size: { type: Number, default: 36 }
})

const failed = ref(false)
const src = computed(() => avatarUrl(props.avatar))
const initial = computed(() => (props.name || '校').trim().charAt(0) || '校')

watch(src, () => { failed.value = false })
</script>

<style scoped>
.user-avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  overflow: hidden;
  flex: none;
  color: #fff;
  font-weight: 600;
  user-select: none;
}
.user-avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.avatar-initial {
  line-height: 1;
}
</style>
