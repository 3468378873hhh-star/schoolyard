<template>
  <!-- 移动端底部导航（v2.8.0）：首页 / 视频 / 发布 / 消息 / 我的，触控 ≥44px + 安全区 -->
  <nav class="m-bottom-nav" aria-label="移动端主导航">
    <router-link to="/" class="m-nav-item" :class="{ active: isActive('/') }">
      <span class="m-nav-icon">🏠</span><span>首页</span>
    </router-link>
    <router-link to="/videos" class="m-nav-item" :class="{ active: isActive('/videos') || isActive('/video/') }">
      <span class="m-nav-icon">▶️</span><span>视频</span>
    </router-link>
    <router-link :to="publishPath" class="m-nav-item m-nav-publish" :class="{ active: isActive('/write') || isActive('/publish-video') }" aria-label="发布">
      <span class="m-publish-btn">＋</span><span>发布</span>
    </router-link>
    <router-link to="/notifications" class="m-nav-item" :class="{ active: isActive('/notifications') }">
      <span class="m-nav-icon m-nav-bell">
        🔔
        <span v-if="unreadCount > 0" class="m-nav-badge">{{ unreadCount > 99 ? '99+' : unreadCount }}</span>
      </span>
      <span>消息</span>
    </router-link>
    <router-link :to="profilePath" class="m-nav-item" :class="{ active: isActive('/profile') || isActive('/channel') || isActive('/favorites') || isActive('/login') || isActive('/register') }">
      <span class="m-nav-icon">👤</span><span>我的</span>
    </router-link>
  </nav>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getUnreadCount } from '../api/social'
import { getCurrentUser } from '../utils/index.ts'

const route = useRoute()
const unreadCount = ref(0)
// 登录态用响应式 ref 持有并在路由变化时刷新（v2.8.1）：此前 computed 直接读
// localStorage 无响应式依赖，登录成功后底栏「我的/发布」仍跳登录页，必须刷新才好
const currentUser = ref(getCurrentUser())
let pollTimer = null

const isActive = (prefix) => (prefix === '/' ? route.path === '/' : route.path.startsWith(prefix))
const profilePath = computed(() =>
  currentUser.value ? `/channel/${currentUser.value.id}` : '/login'
)
const publishPath = computed(() => (currentUser.value ? '/write' : '/login'))

const loadUnread = async () => {
  currentUser.value = getCurrentUser()
  const user = currentUser.value
  if (!user) {
    unreadCount.value = 0
    return
  }
  try {
    const res = await getUnreadCount(user.id)
    if (res.success && res.data) unreadCount.value = res.data.count || 0
  } catch {
    // 静默：角标失败不影响导航
  }
}

onMounted(() => {
  loadUnread()
  pollTimer = setInterval(loadUnread, 60000)
})
onUnmounted(() => {
  if (pollTimer) clearInterval(pollTimer)
})
watch(() => route.fullPath, loadUnread)
</script>

<style scoped>
.m-bottom-nav {
  display: flex; position: fixed; z-index: 1000;
  left: 12px; right: 12px; bottom: calc(10px + env(safe-area-inset-bottom));
  background: var(--v3-glass-strong);
  backdrop-filter: blur(16px) saturate(1.4);
  -webkit-backdrop-filter: blur(16px) saturate(1.4);
  border: 1px solid var(--v3-line); border-radius: 999px;
  box-shadow: var(--md-shadow-3);
  padding: 6px;
}
@media (min-width: 769px) {
  .m-bottom-nav { left: 50%; right: auto; transform: translateX(-50%); width: min(496px, calc(100% - 24px)); }
}
.m-nav-item {
  flex: 1; min-width: 0; min-height: 52px;
  display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 1px;
  font-size: 11px; font-weight: 600; color: var(--v3-muted);
  text-decoration: none; border-radius: 999px; -webkit-tap-highlight-color: transparent;
}
.m-nav-icon { position: relative; font-size: 19px; line-height: 1.2; padding: 2px 16px; border-radius: 999px; transition: background-color var(--md-motion-fast), transform var(--md-motion-fast); }
.m-nav-item:active .m-nav-icon { transform: scale(0.92); }
.m-nav-item.active { color: var(--v3-ink); font-weight: 800; }
.m-nav-item.active .m-nav-icon { background: var(--v3-ink); color: var(--v3-bg); }
html.dark .m-nav-item.active .m-nav-icon { background: var(--v3-accent); color: #111110; }
.m-nav-badge {
  position: absolute; top: -3px; right: 6px; min-width: 18px; height: 18px; padding: 0 5px;
  border-radius: 999px; background: var(--md-error); color: #fff;
  font-size: 11px; font-weight: 800; display: flex; align-items: center; justify-content: center;
}
html.dark .m-nav-badge { color: #2a0a08; }
.m-publish-btn {
  width: 46px; height: 34px; border-radius: 999px;
  background: var(--v3-accent); color: #111110;
  font-size: 22px; font-weight: 900; line-height: 1;
  display: flex; align-items: center; justify-content: center;
  transition: transform var(--md-motion-fast);
}
.m-nav-publish:active .m-publish-btn { transform: scale(0.92); }
.m-nav-publish.active .m-publish-btn { box-shadow: 0 0 0 2px var(--v3-ink); }
</style>
