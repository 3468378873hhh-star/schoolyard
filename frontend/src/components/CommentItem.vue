<template>
  <div class="comment-item" :id="`comment-${comment.id}`" :class="{ highlighted: isHighlighted }">
    <UserAvatar :avatar="comment.userAvatar" :name="displayName" :size="depth > 0 ? 30 : 36" />
    <div class="comment-main">
      <div class="comment-head">
        <span class="comment-name">{{ displayName }}</span>
        <span v-if="comment.pinned" class="badge pinned-badge">📌 置顶</span>
        <span v-if="isAuthor" class="badge author-badge">作者</span>
        <span class="comment-time">{{ formatTime(comment.createdAt) }}</span>
      </div>
      <p class="comment-content">{{ comment.content }}</p>
      <div class="comment-actions">
        <button
          class="reply-btn like-btn"
          :class="{ liked: likedByMe }"
          :aria-pressed="likedByMe"
          @click="toggleLike"
        >
          {{ likedByMe ? '❤️' : '🤍' }} {{ likeCount || '' }}
        </button>
        <button v-if="canReply" class="reply-btn" @click="toggleReply">回复</button>
        <button v-if="canPin && depth === 0" class="reply-btn" @click="$emit('pin', comment)">
          {{ comment.pinned ? '取消置顶' : '置顶' }}
        </button>
      </div>
      <div v-if="showReplyBox" class="reply-box">
        <textarea
          v-model="replyText"
          class="reply-input"
          rows="2"
          :placeholder="`回复 ${displayName}...`"
        ></textarea>
        <div class="reply-actions">
          <button class="btn-tonal small" @click="showReplyBox = false">取消</button>
          <button class="btn-primary small" :disabled="submitting || !replyText.trim()" @click="submitReply">
            {{ submitting ? '发表中...' : '发表回复' }}
          </button>
        </div>
      </div>
      <template v-if="comment.children && comment.children.length">
        <button
          v-if="childrenFolded"
          class="fold-btn"
          @click="childrenExpanded = true"
        >
          展开 {{ comment.children.length }} 条回复 ▾
        </button>
        <div v-else class="comment-children">
          <CommentItem
            v-for="child in comment.children"
            :key="child.id"
            :comment="child"
            :depth="depth + 1"
            :can-reply="canReply"
            :author-id="authorId"
            :can-pin="canPin"
            :highlight-id="highlightId"
            @reply="$emit('reply', $event)"
            @pin="$emit('pin', $event)"
          />
          <button
            v-if="depth >= 2 && comment.children.length"
            class="fold-btn"
            @click="childrenExpanded = false"
          >
            收起回复 ▴
          </button>
        </div>
      </template>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import UserAvatar from './UserAvatar.vue'
import { formatTime, getCurrentUser } from '../utils'
import { toggleCommentLike } from '../api/comment'

const props = defineProps({
  comment: { type: Object, required: true },
  depth: { type: Number, default: 0 },
  canReply: { type: Boolean, default: false },
  // 文章作者 id：评论者与之相同显示「作者」标识（v2.7.0）
  authorId: { type: [Number, String], default: null },
  // 当前用户可置顶（文章作者/管理员，v2.7.0）
  canPin: { type: Boolean, default: false },
  // 通知直达高亮的评论 id（v2.7.0）
  highlightId: { type: [Number, String], default: null }
})

const emit = defineEmits(['reply', 'pin'])

const displayName = computed(() => props.comment.userName || `用户${props.comment.userId ?? ''}`)
const isAuthor = computed(
  () => props.authorId != null && String(props.comment.userId) === String(props.authorId)
)
const isHighlighted = computed(
  () => props.highlightId != null && String(props.comment.id) === String(props.highlightId)
)
// 深层嵌套折叠（v2.7.0）：depth>=2 的子回复默认折叠；高亮评论在子树中时自动展开
const childrenExpanded = ref(false)
const subtreeHasHighlight = (node) =>
  (node.children || []).some(
    (c) => String(c.id) === String(props.highlightId) || subtreeHasHighlight(c)
  )
const childrenFolded = computed(
  () =>
    props.depth >= 2 &&
    !childrenExpanded.value &&
    !(props.highlightId != null && subtreeHasHighlight(props.comment))
)
const showReplyBox = ref(false)
const submitting = ref(false)
// 评论点赞乐观更新（v2.7.0）：先本地切换，失败回滚
const likedByMe = ref(!!props.comment.likedByMe)
const likeCount = ref(props.comment.likeCount || 0)
watch(
  () => [props.comment.likedByMe, props.comment.likeCount],
  ([liked, count]) => {
    likedByMe.value = !!liked
    likeCount.value = count || 0
  }
)
const likeBusy = ref(false)
const toggleLike = async () => {
  if (likeBusy.value) return
  if (!getCurrentUser()) {
    ElMessage.warning('请先登录后再点赞')
    return
  }
  const prevLiked = likedByMe.value
  const prevCount = likeCount.value
  likedByMe.value = !prevLiked
  likeCount.value = Math.max(0, prevCount + (likedByMe.value ? 1 : -1))
  likeBusy.value = true
  try {
    const res = await toggleCommentLike(props.comment.id)
    if (res.success && res.data) {
      likedByMe.value = !!res.data.liked
      likeCount.value = res.data.likeCount ?? likeCount.value
    } else {
      likedByMe.value = prevLiked
      likeCount.value = prevCount
      ElMessage.error(res.message || '点赞失败')
    }
  } catch {
    likedByMe.value = prevLiked
    likeCount.value = prevCount
    ElMessage.error('点赞失败，请稍后再试')
  } finally {
    likeBusy.value = false
  }
}
// 回复草稿自动保存（v2.7.0）：按评论 id 存 localStorage，发表后清除
const replyDraftKey = `campus-blog-reply-draft:${props.comment.id}`
const replyText = ref('')
try {
  replyText.value = localStorage.getItem(replyDraftKey) || ''
} catch { /* 忽略 */ }
watch(replyText, (v) => {
  try {
    if (v.trim()) localStorage.setItem(replyDraftKey, v)
    else localStorage.removeItem(replyDraftKey)
  } catch { /* 忽略 */ }
})

const toggleReply = () => {
  showReplyBox.value = !showReplyBox.value
}

const submitReply = () => {
  const content = replyText.value.trim()
  if (!content || submitting.value) return
  submitting.value = true
  // 父组件完成发表后刷新列表，本组件随之重建
  emit('reply', { parentId: props.comment.id, content, done: () => { submitting.value = false } })
  replyText.value = ''
  showReplyBox.value = false
}
</script>

<style scoped>
.comment-item {
  display: flex;
  gap: 12px;
  padding: 14px 10px;
  border-radius: var(--md-radius-md);
  scroll-margin-top: 96px;
  transition: background-color var(--md-motion-slow);
}
.comment-item.highlighted {
  background: var(--md-primary-container);
  box-shadow: inset 0 0 0 1px var(--md-primary);
}
.badge {
  font-size: 11px;
  font-weight: 700;
  padding: 1px 8px;
  border-radius: 999px;
}
.author-badge {
  background: var(--md-primary);
  color: var(--md-on-primary);
}
.pinned-badge {
  background: var(--md-tertiary-container);
  color: var(--md-on-tertiary-container);
}
.like-btn.liked { font-weight: 700; }
.like-btn:active { transform: scale(0.92); }
.fold-btn {
  border: none;
  background: transparent;
  color: var(--md-primary);
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  padding: 8px 10px;
  min-height: 40px;
  border-radius: 999px;
  font-family: inherit;
}
.fold-btn:active { background: var(--md-state-press); }
.comment-main {
  flex: 1;
  min-width: 0;
}
.comment-head {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 4px;
}
.comment-name {
  font-weight: 600;
  font-size: 14px;
  color: var(--md-on-surface);
}
.comment-time {
  font-size: 12px;
  color: var(--md-on-surface-variant);
}
.comment-content {
  font-size: 14px;
  line-height: 1.7;
  color: var(--md-on-surface);
  white-space: pre-wrap;
  word-break: break-word;
}
.comment-actions {
  margin-top: 4px;
}
.reply-btn {
  border: none;
  background: transparent;
  color: var(--md-primary);
  font-size: 13px;
  cursor: pointer;
  padding: 4px 8px;
  border-radius: 999px;
}
.reply-btn:hover {
  background: var(--md-primary-container);
}
.reply-btn:active { transform: scale(0.94); }
.reply-box {
  margin-top: 8px;
}
.reply-input {
  width: 100%;
  padding: 10px 14px;
  border: 1px solid var(--md-outline-variant);
  border-radius: var(--md-radius-md);
  background: var(--md-surface-container-lowest);
  color: var(--md-on-surface);
  font-size: 14px;
  resize: vertical;
  outline: none;
  font-family: inherit;
}
.reply-input:focus {
  border-color: var(--md-primary);
}
.reply-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 8px;
}
.comment-children {
  margin-top: 6px;
  padding-left: 16px;
  border-left: 2px solid var(--md-surface-container-high);
}
.comment-children .comment-item {
  padding: 10px 0;
}
</style>
