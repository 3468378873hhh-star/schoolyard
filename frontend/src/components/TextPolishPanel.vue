<template>
  <div v-if="open" class="polish-mask" @click.self="close">
    <section class="polish-panel md-card" role="dialog" aria-modal="true" aria-label="AI 文字优化">
      <header class="polish-head">
        <div>
          <h2>✨ AI 文字优化</h2>
          <p>选一种风格，一键润色标题与正文；优化稿可预览对比，不满意可保留原文。</p>
        </div>
        <button type="button" class="polish-close" aria-label="关闭" @click="close">✕</button>
      </header>

      <div class="style-row" role="radiogroup" aria-label="优化风格">
        <button
          v-for="style in styles"
          :key="style.key"
          type="button"
          class="style-chip"
          :class="{ active: selectedStyle === style.key }"
          role="radio"
          :aria-checked="selectedStyle === style.key"
          :disabled="loading"
          @click="selectedStyle = style.key"
        >
          <span class="style-name">{{ style.name }}</span>
          <span class="style-desc">{{ style.desc }}</span>
        </button>
      </div>

      <p v-if="hint" class="polish-hint">{{ hint }}</p>
      <p v-if="errorMessage" class="polish-error">{{ errorMessage }}</p>

      <div v-if="loading" class="polish-loading">
        <span class="spinner" aria-hidden="true"></span>
        <span>{{ loadingText }}</span>
      </div>

      <div v-else-if="result" class="compare-list">
        <div v-for="field in visibleFields" :key="field.key" class="compare-item">
          <h3>{{ field.label }}</h3>
          <div class="compare-grid">
            <div class="compare-col">
              <span class="compare-tag">原文</span>
              <p class="compare-text">{{ displayText(field.value) }}</p>
            </div>
            <div class="compare-col polished">
              <span class="compare-tag accent">优化稿</span>
              <p class="compare-text">{{ displayText(result[field.key]) }}</p>
            </div>
          </div>
        </div>
        <p v-if="result.provider" class="provider-note">
          {{ result.provider === 'deepseek' ? '由 DeepSeek 大模型优化' : '由本地优化引擎处理' }}
        </p>
        <div v-if="result.changes?.length" class="meta-block">
          <h4>本次优化</h4>
          <ul>
            <li v-for="change in result.changes" :key="change">{{ change }}</li>
          </ul>
        </div>
        <div v-if="result.suggestions?.length" class="meta-block">
          <h4>写作建议</h4>
          <ul>
            <li v-for="suggestion in result.suggestions" :key="suggestion">{{ suggestion }}</li>
          </ul>
        </div>
      </div>

      <footer class="polish-actions">
        <button type="button" class="btn-tonal" :disabled="loading" @click="close">
          保留原文
        </button>
        <button
          v-if="result"
          type="button"
          class="btn-tonal"
          :disabled="loading"
          @click="generate(true)"
        >
          🔄 再优化一版
        </button>
        <button
          v-if="!result"
          type="button"
          class="btn-primary"
          :disabled="loading || !canGenerate"
          @click="generate(false)"
        >
          {{ loading ? '优化中…' : '开始优化' }}
        </button>
        <button
          v-else
          type="button"
          class="btn-primary"
          :disabled="loading"
          @click="applyResult"
        >
          应用优化稿
        </button>
      </footer>
    </section>
  </div>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
// ElMessage 由 unplugin-auto-import + ElementPlusResolver 按需注入（v2.6.0）
import { polishText } from '../api/smart'

const props = defineProps({
  open: { type: Boolean, default: false },
  // fields: [{ key: 'title'|'summary'|'content', label, value }]
  fields: { type: Array, default: () => [] }
})
const emit = defineEmits(['update:open', 'apply'])

const styles = [
  { key: 'elegant', name: '优美文艺', desc: '意象舒展，文采适度' },
  { key: 'concise', name: '简洁流畅', desc: '去冗余，短句明快' },
  { key: 'lively', name: '活泼生动', desc: '有活力，适合视频' },
  { key: 'formal', name: '正式规范', desc: '书面语，条理清晰' }
]

const selectedStyle = ref('elegant')
const loading = ref(false)
const loadingSeconds = ref(0)
const result = ref(null)
const errorMessage = ref('')
const variant = ref(0)
let loadingTimer = null

const visibleFields = computed(() =>
  props.fields.filter((field) => (field.value || '').trim())
)
const totalLength = computed(() =>
  visibleFields.value.reduce((sum, field) => sum + field.value.trim().length, 0)
)
const canGenerate = computed(() => totalLength.value >= 4)
const hint = computed(() => {
  if (totalLength.value === 0) return '内容为空，先写点什么再来优化吧。'
  if (totalLength.value < 4) return '文字太短，至少写 4 个字再优化效果更好。'
  if (totalLength.value > 20000) return '文字较长，将分段处理，稍等片刻。'
  return ''
})
const loadingText = computed(() =>
  loadingSeconds.value >= 4
    ? '服务器可能正在唤醒，优化中，请稍候…'
    : '正在润色文字…'
)

watch(
  () => props.open,
  (open) => {
    if (open) {
      result.value = null
      errorMessage.value = ''
      variant.value = 0
    }
  }
)

const displayText = (text) => {
  const value = String(text || '')
  // 正文含 HTML 时对比区展示纯文本，避免标签干扰阅读；应用时仍写入完整优化稿
  return /<[a-z][\s\S]*>/i.test(value)
    ? value.replace(/<[^>]+>/g, '\n').replace(/\n{2,}/g, '\n').trim()
    : value
}

const generate = async (again) => {
  if (loading.value) return
  if (!canGenerate.value) {
    errorMessage.value = hint.value
    return
  }
  if (again) variant.value += 1
  loading.value = true
  loadingSeconds.value = 0
  errorMessage.value = ''
  loadingTimer = window.setInterval(() => {
    loadingSeconds.value += 1
  }, 1000)
  try {
    const payload = { style: selectedStyle.value, variant: variant.value }
    for (const field of visibleFields.value) {
      payload[field.key] = field.value
    }
    const res = await polishText(payload)
    if (res.success && res.data) {
      result.value = res.data
    } else {
      errorMessage.value = res.message || '优化失败，请稍后再试'
    }
  } catch (err) {
    const status = err?.response?.status
    if (status === 401) errorMessage.value = '登录状态已失效，请重新登录后再优化'
    else if (status === 429) errorMessage.value = '优化太频繁了，稍等一分钟再试'
    else if (err?.code === 'ECONNABORTED')
      errorMessage.value = '服务器响应超时（可能正在唤醒），请稍后重试'
    else errorMessage.value = err?.response?.data?.message || '优化失败，请检查网络后重试'
  } finally {
    loading.value = false
    if (loadingTimer) window.clearInterval(loadingTimer)
    loadingTimer = null
  }
}

const applyResult = () => {
  if (!result.value) return
  const applied = {}
  for (const field of visibleFields.value) {
    if (result.value[field.key]) applied[field.key] = result.value[field.key]
  }
  emit('apply', applied)
  ElMessage.success('已应用优化稿，可随时撤销恢复原文')
  close()
}

const close = () => {
  if (loading.value) return
  emit('update:open', false)
}
</script>

<style scoped>
.polish-mask {
  position: fixed;
  inset: 0;
  z-index: 1200;
  background: rgba(18, 14, 36, 0.52);
  backdrop-filter: blur(4px);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
}
.polish-panel {
  width: min(880px, 100%);
  max-height: min(88vh, 920px);
  overflow-y: auto;
  padding: 26px;
  border-radius: var(--md-radius-xl, 24px);
}
.polish-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}
.polish-head h2 {
  font-size: 21px;
  color: var(--md-on-surface);
  margin-bottom: 6px;
}
.polish-head p {
  font-size: 13px;
  line-height: 1.6;
  color: var(--md-on-surface-variant);
}
.polish-close {
  flex: none;
  width: 40px;
  height: 40px;
  border: none;
  border-radius: 999px;
  background: var(--md-surface-container);
  color: var(--md-on-surface);
  cursor: pointer;
  font-family: inherit;
}
.style-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10px;
  margin: 20px 0 14px;
}
.style-chip {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 4px;
  padding: 13px 14px;
  min-height: 64px;
  border: 1px solid var(--md-outline-variant);
  border-radius: var(--md-radius-lg);
  background: var(--md-surface-container-lowest);
  color: var(--md-on-surface);
  cursor: pointer;
  font-family: inherit;
  text-align: left;
  transition: border-color 0.18s, background-color 0.18s, transform 0.18s;
}
.style-chip:active {
  transform: scale(0.98);
}
.style-chip.active {
  border-color: var(--md-primary);
  background: var(--md-primary-container);
  color: var(--md-on-primary-container);
}
.style-name {
  font-size: 15px;
  font-weight: 700;
}
.style-desc {
  font-size: 12px;
  opacity: 0.82;
  line-height: 1.45;
}
.polish-hint,
.polish-error {
  border-radius: var(--md-radius-md);
  padding: 11px 14px;
  font-size: 13px;
  line-height: 1.6;
  margin-bottom: 12px;
}
.polish-hint {
  background: var(--md-surface-container);
  color: var(--md-on-surface-variant);
}
.polish-error {
  background: var(--md-tertiary-container);
  color: var(--md-on-tertiary-container);
}
.polish-loading {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 44px 0;
  color: var(--md-on-surface-variant);
  font-size: 14px;
}
.spinner {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  border: 3px solid var(--md-outline-variant);
  border-top-color: var(--md-primary);
  animation: polish-spin 0.8s linear infinite;
}
@keyframes polish-spin {
  to {
    transform: rotate(360deg);
  }
}
.compare-list {
  display: grid;
  gap: 18px;
}
.compare-item h3 {
  font-size: 15px;
  color: var(--md-on-surface);
  margin-bottom: 10px;
}
.compare-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}
.compare-col {
  border: 1px solid var(--md-outline-variant);
  border-radius: var(--md-radius-lg);
  background: var(--md-surface-container-lowest);
  padding: 14px;
  min-width: 0;
}
.compare-col.polished {
  border-color: var(--md-primary);
  background: var(--md-primary-container);
  color: var(--md-on-primary-container);
}
.compare-tag {
  display: inline-block;
  font-size: 11px;
  font-weight: 700;
  padding: 2px 9px;
  border-radius: 999px;
  background: var(--md-surface-container-highest);
  color: var(--md-on-surface-variant);
  margin-bottom: 9px;
}
.compare-tag.accent {
  background: var(--md-primary);
  color: var(--md-on-primary);
}
.compare-text {
  white-space: pre-wrap;
  word-break: break-word;
  font-size: 14px;
  line-height: 1.8;
  max-height: 300px;
  overflow-y: auto;
}
.provider-note { font-size: 12px; opacity: .65; margin: 4px 0 0; }
.meta-block {
  background: var(--md-surface-container);
  border-radius: var(--md-radius-lg);
  padding: 14px 16px;
}
.meta-block h4 {
  font-size: 13px;
  color: var(--md-on-surface);
  margin-bottom: 7px;
}
.meta-block ul {
  margin: 0;
  padding-left: 18px;
  font-size: 13px;
  line-height: 1.7;
  color: var(--md-on-surface-variant);
}
.polish-actions {
  display: flex;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 20px;
}
/* 移动端：底部抽屉式全屏面板，触控目标充足 */
@media (max-width: 768px) {
  .polish-mask {
    align-items: flex-end;
    padding: 0;
  }
  .polish-panel {
    width: 100%;
    max-height: 94dvh;
    border-radius: 24px 24px 0 0;
    padding: 20px 16px calc(18px + env(safe-area-inset-bottom));
  }
  .style-row {
    grid-template-columns: 1fr 1fr;
  }
  .compare-grid {
    grid-template-columns: 1fr;
  }
  .compare-text {
    max-height: 220px;
  }
  .polish-actions .btn-primary,
  .polish-actions .btn-tonal {
    flex: 1;
    min-height: 48px;
  }
}
html[data-view='mobile'] .polish-mask {
  align-items: flex-end;
  padding: 0;
}
html[data-view='mobile'] .polish-panel {
  width: 100%;
  max-height: 94dvh;
  border-radius: 24px 24px 0 0;
}
</style>
