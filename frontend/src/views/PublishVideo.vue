<template>
  <div class="publish-page">
    <h1 class="page-title">🎬 发布视频</h1>
    <p class="page-subtitle">粘贴 B站 / YouTube 链接或 MP4 直链，即可分享到校园视频</p>

    <form class="publish-card md-card" @submit.prevent="handleSubmit">
      <div class="form-item">
        <label class="form-label">视频标题 <span class="required">*</span></label>
        <input v-model="form.title" class="form-input" type="text" maxlength="100" placeholder="给视频起个吸引人的标题" />
      </div>

      <div class="form-item">
        <label class="form-label">视频链接 <span class="required">*</span></label>
        <input
          v-model="form.url"
          class="form-input"
          type="url"
          placeholder="例如 https://www.bilibili.com/video/BV... 或 https://.../video.mp4"
        />
        <p v-if="sourceInfo.label" class="source-tip" :class="{ ok: sourceInfo.type !== 'unknown', bad: sourceInfo.type === 'unknown' }">
          {{ sourceInfo.type === 'unknown' ? '⚠️' : '✅' }} {{ sourceInfo.label }}
        </p>
      </div>

      <div class="form-item">
        <label class="form-label">视频简介</label>
        <textarea v-model="form.description" class="form-input form-textarea" rows="4" placeholder="介绍一下这个视频的内容（可选）"></textarea>
      </div>

      <div class="form-row">
        <div class="form-item">
          <label class="form-label">分类</label>
          <select v-model="form.categoryId" class="form-input">
            <option :value="null">未分类</option>
            <option v-for="category in categories" :key="category.id" :value="category.id">{{ category.name }}</option>
          </select>
        </div>
        <div class="form-item">
          <label class="form-label">时长（秒）</label>
          <input v-model.number="form.duration" class="form-input" type="number" min="0" placeholder="例如 180（可选）" />
        </div>
      </div>

      <div class="form-item">
        <label class="form-label">标签（逗号分隔）</label>
        <input v-model="tagsText" class="form-input" type="text" placeholder="例如：校园日常, 社团, 运动会" />
      </div>

      <div class="form-item switch-item">
        <div>
          <div class="form-label">设为 Shorts 短视频</div>
          <p class="switch-desc">开启后会出现在视频页与首页的 Shorts 横滑区（建议 60 秒以内的竖版视频）</p>
        </div>
        <el-switch v-model="form.isShort" />
      </div>

      <div class="polish-bar">
        <button type="button" class="btn-tonal polish-btn" @click="polishOpen = true">
          ✨ AI 优化文字
        </button>
        <button
          v-if="polishBackup"
          type="button"
          class="btn-tonal polish-btn"
          @click="undoPolish"
        >
          ↩️ 撤销优化
        </button>
        <span class="polish-tip">标题与简介一键润色，可预览对比再应用</span>
      </div>

      <p v-if="errorMessage" class="error-tip">{{ errorMessage }}</p>

      <div class="form-actions">
        <button type="button" class="btn-tonal" @click="router.back()">取消</button>
        <button type="submit" class="btn-primary" :disabled="submitting">
          {{ submitting ? '发布中...' : '发布视频' }}
        </button>
      </div>
    </form>

    <TextPolishPanel
      v-model:open="polishOpen"
      :fields="polishFields"
      @apply="applyPolish"
    />
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
// ElMessage/ElMessageBox 由 unplugin-auto-import + ElementPlusResolver 按需注入（v2.6.0）
import { getCategories } from '../api/category'
import { publishVideo } from '../api/social'
import TextPolishPanel from '../components/TextPolishPanel.vue'
import { getCurrentUser, detectVideoSource } from '../utils'

const router = useRouter()
const categories = ref([])
const tagsText = ref('')
const submitting = ref(false)
const errorMessage = ref('')

const form = reactive({
  title: '',
  url: '',
  description: '',
  categoryId: null,
  duration: null,
  isShort: false
})

const sourceInfo = computed(() => detectVideoSource(form.url))
const polishOpen = ref(false)
const polishBackup = ref(null)

// 视频简介复用优化接口的 summary 字段
const polishFields = computed(() => [
  { key: 'title', label: '视频标题', value: form.title },
  { key: 'summary', label: '视频简介', value: form.description }
])

const applyPolish = (applied) => {
  polishBackup.value = { title: form.title, description: form.description }
  if (applied.title) form.title = applied.title.slice(0, 100)
  if (applied.summary) form.description = applied.summary
}

const undoPolish = () => {
  if (!polishBackup.value) return
  form.title = polishBackup.value.title
  form.description = polishBackup.value.description
  polishBackup.value = null
  ElMessage.success('已恢复优化前的原文')
}

onMounted(() => {
  if (!getCurrentUser()) {
    ElMessage.warning('请先登录后再发布视频')
    router.push('/login')
    return
  }
  loadCategories()
})

const loadCategories = async () => {
  try {
    const res = await getCategories()
    if (res.success) categories.value = res.data || []
  } catch (err) {
    console.error('加载分类失败:', err)
  }
}

const handleSubmit = async () => {
  errorMessage.value = ''
  const user = getCurrentUser()
  if (!user) {
    ElMessage.warning('请先登录后再发布视频')
    router.push('/login')
    return
  }
  if (!form.title.trim()) {
    errorMessage.value = '请填写视频标题'
    return
  }
  if (!form.url.trim()) {
    errorMessage.value = '请填写视频链接'
    return
  }
  if (sourceInfo.value.type === 'unknown') {
    errorMessage.value = '无法识别该链接，请粘贴 B站 / YouTube 链接或 MP4 直链'
    return
  }

  const tags = tagsText.value
    .split(/[,，]/)
    .map((t) => t.trim())
    .filter(Boolean)

  submitting.value = true
  try {
    const res = await publishVideo({
      title: form.title.trim(),
      description: form.description.trim(),
      url: form.url.trim(),
      categoryId: form.categoryId,
      authorId: user.id,
      duration: form.duration || null,
      isShort: form.isShort ? 1 : 0,
      tags
    })
    if (res.success && res.data) {
      ElMessage.success('视频发布成功')
      router.push(`/video/${res.data.id}`)
    } else {
      errorMessage.value = res.message || '发布失败，请稍后再试'
      ElMessage.error(errorMessage.value)
    }
  } catch (err) {
    errorMessage.value = err?.response?.data?.message || '发布失败，请检查网络后重试'
    ElMessage.error(errorMessage.value)
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.publish-page {
  max-width: 760px;
  margin: 0 auto;
}
.publish-card {
  padding: 30px;
}
.form-item {
  margin-bottom: 20px;
}
.form-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 18px;
}
.form-label {
  display: block;
  font-size: 14px;
  font-weight: 600;
  color: var(--md-on-surface);
  margin-bottom: 8px;
}
.required {
  color: var(--md-error);
}
.form-input {
  width: 100%;
  padding: 12px 16px;
  border: 1px solid var(--md-outline-variant);
  border-radius: var(--md-radius-md);
  background: var(--md-surface-container-lowest);
  color: var(--md-on-surface);
  font-size: 15px;
  outline: none;
  font-family: inherit;
  transition: border-color 0.2s;
}
.form-input:focus {
  border-color: var(--md-primary);
}
.form-textarea {
  resize: vertical;
  line-height: 1.6;
}
.source-tip {
  margin-top: 8px;
  font-size: 13px;
}
.source-tip.ok {
  color: #2e7d32;
}
.source-tip.bad {
  color: var(--md-error);
}
html.dark .source-tip.ok {
  color: #a5d6a7;
}
.switch-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  background: var(--md-surface-container);
  border-radius: var(--md-radius-md);
  padding: 14px 18px;
}
.switch-item .form-label {
  margin-bottom: 2px;
}
.switch-desc {
  font-size: 12px;
  color: var(--md-on-surface-variant);
}
.error-tip {
  background: var(--md-tertiary-container);
  color: var(--md-on-tertiary-container);
  border-radius: var(--md-radius-md);
  padding: 12px 16px;
  font-size: 14px;
  margin-bottom: 18px;
}
.form-actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
}
.polish-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 18px;
}
.polish-btn {
  min-height: 42px;
}
.polish-tip {
  font-size: 12px;
  color: var(--md-on-surface-variant);
}
@media (max-width: 640px) {
  .form-row {
    grid-template-columns: 1fr;
  }
  .publish-card {
    padding: 20px;
  }
}

/* v3.0.0 */ input, textarea, select { border-color: var(--v3-line); }

</style>
