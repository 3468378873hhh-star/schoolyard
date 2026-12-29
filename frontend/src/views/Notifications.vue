<template>
  <div class="notifications-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">🔔 通知</h1>
        <p class="page-subtitle">评论、点赞、关注与订阅更新都在这里</p>
      </div>
      <button class="btn-tonal" :disabled="markingAll || !hasUnread" @click="markAllRead">
        {{ markingAll ? '处理中...' : '全部已读' }}
      </button>
    </div>

    <div class="chip-row tabs-row">
      <button
        v-for="tab in tabs"
        :key="tab.value"
        class="chip"
        :class="{ active: activeType === tab.value }"
        @click="selectTab(tab.value)"
      >
        {{ tab.label }}
        <span v-if="unreadGroups[tab.value || 'all']" class="tab-badge">
          {{ unreadGroups[tab.value || 'all'] > 99 ? '99+' : unreadGroups[tab.value || 'all'] }}
        </span>
      </button>
    </div>

    <div v-if="loading" class="skeleton-list" aria-label="加载中">
      <div v-for="n in 3" :key="n" class="skeleton-card">
        <div class="skeleton-lines">
          <div class="skeleton-line title"></div>
          <div class="skeleton-line"></div>
        </div>
      </div>
    </div>
    <div v-else-if="!notifications.length" class="empty-state">
      <div class="empty-state-icon">🔕</div>
      <div class="empty-state-title">暂无通知</div>
      <p class="empty-state-text">{{ activeType ? '这个分类下还没有通知，看看全部通知吧。' : '有新的评论、点赞、关注或订阅更新时，会出现在这里。' }}</p>
      <div class="empty-state-actions">
        <button v-if="activeType" class="btn-primary" @click="selectTab('')">查看全部通知</button>
        <router-link to="/" class="btn-tonal">去首页看看</router-link>
      </div>
    </div>
    <div v-else class="notification-list">
      <article
        v-for="item in notifications"
        :key="item.id"
        class="notification-item"
        :class="{ unread: !item.isRead }"
        @click="openNotification(item)"
      >
        <span class="notification-icon">{{ typeIcon(item.type) }}</span>
        <div class="notification-main">
          <div class="notification-title">
            <span v-if="item.actorName" class="actor-name">{{ item.actorName }}</span>
            {{ item.title }}
          </div>
          <p v-if="item.content" class="notification-content">{{ item.content }}</p>
          <div class="notification-time">{{ formatTime(item.createdAt) }}</div>
        </div>
        <span v-if="!item.isRead" class="unread-dot"></span>
      </article>
    </div>

    <el-pagination
      v-if="total > pageSize"
      class="list-pagination"
      background
      layout="prev, pager, next, total"
      :total="total"
      :page-size="pageSize"
      :current-page="currentPage"
      @current-change="handlePageChange"
    />
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
// ElMessage/ElMessageBox 由 unplugin-auto-import + ElementPlusResolver 按需注入（v2.6.0）
import { getNotifications, markNotificationsRead, getUnreadCount } from '../api/social'
import { getCurrentUser, formatTime } from '../utils'

const router = useRouter()
const currentUser = ref(getCurrentUser())
const notifications = ref([])
const loading = ref(true)
const markingAll = ref(false)
const activeType = ref('')
const currentPage = ref(1)
const pageSize = ref(15)
const total = ref(0)

const tabs = [
  { value: '', label: '全部' },
  { value: 'comment', label: '评论' },
  { value: 'reply', label: '回复' },
  { value: 'interaction', label: '点赞收藏' },
  { value: 'follow', label: '关注' },
  { value: 'update', label: '订阅更新' }
]

// 分组未读计数（v2.7.0）：以后端 GROUP BY 聚合为准，Tab 角标与全部已读按钮同源
const unreadGroups = ref({})
const hasUnread = computed(
  () => (unreadGroups.value.all || 0) > 0 || notifications.value.some((n) => !n.isRead)
)
const loadUnreadGroups = async () => {
  if (!currentUser.value) return
  try {
    const res = await getUnreadCount(currentUser.value.id)
    if (res.success && res.data) {
      unreadGroups.value = res.data.groups || { all: res.data.count || 0 }
    }
  } catch { /* 角标失败不影响列表 */ }
}

const typeIcon = (type) => {
  const icons = {
    comment: '💬',
    reply: '↩️',
    like: '❤️',
    favorite: '⭐',
    interaction: '❤️',
    follow: '👥',
    update: '🆕',
    article: '📝',
    video: '🎬'
  }
  return icons[type] || '🔔'
}

const loadNotifications = async () => {
  if (!currentUser.value) return
  loading.value = true
  try {
    const params = { userId: currentUser.value.id, page: currentPage.value, size: pageSize.value }
    if (activeType.value) params.type = activeType.value
    const res = await getNotifications(params)
    if (res.success) {
      notifications.value = res.data || []
      total.value = res.total ?? notifications.value.length
    }
  } catch (err) {
    console.error('加载通知失败:', err)
  } finally {
    loading.value = false
  }
}

const selectTab = (value) => {
  activeType.value = value
  currentPage.value = 1
  loadNotifications()
}

const handlePageChange = (page) => {
  currentPage.value = page
  loadNotifications()
}

const markRead = async (ids) => {
  try {
    await markNotificationsRead({ userId: currentUser.value.id, ids })
  } catch (err) {
    console.error('标记已读失败:', err)
  }
}

const openNotification = async (item) => {
  if (!item.isRead) {
    item.isRead = 1
    await markRead([item.id])
    loadUnreadGroups()
  }
  if (item.targetType === 'article' && item.targetId) {
    // 评论/回复通知直达并高亮评论（v2.7.0，旧通知无 commentId 时只进文章）
    router.push(
      item.commentId
        ? { path: `/article/${item.targetId}`, query: { commentId: item.commentId } }
        : `/article/${item.targetId}`
    )
  } else if (item.targetType === 'video' && item.targetId) {
    router.push(`/video/${item.targetId}`)
  } else if (item.targetType === 'user' && item.targetId) {
    router.push(`/channel/${item.targetId}`)
  } else if (item.actorId) {
    router.push(`/channel/${item.actorId}`)
  }
}

const markAllRead = async () => {
  markingAll.value = true
  try {
    const res = await markNotificationsRead({ userId: currentUser.value.id, all: true })
    if (res.success) {
      notifications.value.forEach((n) => { n.isRead = 1 })
      unreadGroups.value = {}
      ElMessage.success('已全部标记为已读')
    } else {
      ElMessage.error(res.message || '操作失败')
    }
  } catch {
    ElMessage.error('操作失败，请稍后再试')
  } finally {
    markingAll.value = false
  }
}

onMounted(() => {
  if (!currentUser.value) {
    ElMessage.warning('请先登录后查看通知')
    router.push('/login')
    return
  }
  loadNotifications()
  loadUnreadGroups()
})
</script>

<style scoped>
.notifications-page {
  max-width: 800px;
  margin: 0 auto;
}
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}
.tabs-row {
  margin-bottom: 20px;
}
.notification-list {
  display: grid;
  gap: 12px;
}
.notification-item {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  background: var(--md-surface-container-low);
  border-radius: var(--md-radius-lg);
  padding: 16px 18px;
  cursor: pointer;
  transition: background 0.2s, transform 0.2s;
}
.notification-item:hover {
  background: var(--md-surface-container);
  transform: translateY(-1px);
}
.notification-item.unread {
  background: var(--md-primary-container);
}
.notification-item.unread:hover {
  background: var(--md-secondary-container);
}
.notification-icon {
  flex: none;
  width: 42px;
  height: 42px;
  border-radius: 50%;
  background: var(--md-surface-container-lowest);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 19px;
}
.notification-main {
  flex: 1;
  min-width: 0;
}
.notification-title {
  font-size: 15px;
  line-height: 1.55;
  color: var(--md-on-surface);
}
.actor-name {
  font-weight: 700;
  margin-right: 4px;
}
.notification-content {
  margin-top: 4px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--md-on-surface-variant);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.notification-time {
  margin-top: 6px;
  font-size: 12px;
  color: var(--md-on-surface-variant);
}
.unread-dot {
  flex: none;
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: var(--md-error);
  margin-top: 8px;
}
.list-pagination {
  margin-top: 26px;
  justify-content: center;
}
.tab-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 20px;
  height: 20px;
  padding: 0 6px;
  margin-left: 6px;
  border-radius: 999px;
  background: var(--md-error);
  color: #fff;
  font-size: 11px;
  font-weight: 700;
  vertical-align: middle;
}
html.dark .tab-badge { color: #2a0a08; }
.notification-item:active { transform: scale(0.99); }

/* v3.0.0 */ .notification-item { border-color: var(--v3-line); }

</style>
