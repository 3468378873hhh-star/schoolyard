<template>
  <div class="comment-item">
    <UserAvatar :avatar="comment.userAvatar" :name="displayName" :size="depth > 0 ? 30 : 36" />
    <div class="comment-main">
      <div class="comment-head">
        <span class="comment-name">{{ displayName }}</span>
        <span class="comment-time">{{ formatTime(comment.createdAt) }}</span>
      </div>
      <p class="comment-content">{{ comment.content }}</p>
      <div class="comment-actions">
        <button v-if="canReply" class="reply-btn" @click="toggleReply">回复</button>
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
      <div v-if="comment.children && comment.children.length" class="comment-children">
        <CommentItem
          v-for="child in comment.children"
          :key="child.id"
          :comment="child"
          :depth="depth + 1"
          :can-reply="canReply"
          @reply="$emit('reply', $event)"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import UserAvatar from './UserAvatar.vue'
import { formatTime } from '../utils'

const props = defineProps({
  comment: { type: Object, required: true },
  depth: { type: Number, default: 0 },
  canReply: { type: Boolean, default: false }
})

const emit = defineEmits(['reply'])

const displayName = computed(() => props.comment.userName || `用户${props.comment.userId ?? ''}`)
const showReplyBox = ref(false)
const replyText = ref('')
const submitting = ref(false)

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
  padding: 14px 0;
}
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
