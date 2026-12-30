<template>
  <div class="publish-page">
    <h1 class="page-title">🎬 发布视频</h1>
    <p class="page-subtitle">拖拽上传本地视频，或粘贴 B站 / YouTube 链接分享到校园视频</p>

    <form class="publish-card md-card" @submit.prevent="handleSubmit">
      <div class="form-item">
        <label class="form-label">视频标题 <span class="required">*</span></label>
        <input v-model="form.title" class="form-input" type="text" maxlength="100" placeholder="给视频起个吸引人的标题" />
      </div>

      <div class="form-item">
        <label class="form-label">视频来源 <span class="required">*</span></label>
        <div class="mode-tabs" role="tablist">
          <button type="button" class="mode-tab" :class="{ active: mode === 'upload' }" @click="mode = 'upload'">⬆️ 上传本地视频</button>
          <button type="button" class="mode-tab" :class="{ active: mode === 'link' }" @click="mode = 'link'">🔗 粘贴链接</button>
        </div>

        <div v-if="mode === 'upload'">
          <div
            class="drop-zone"
            :class="{ dragging, done: uploadState === 'done' }"
            @click="pickFile"
            @dragover.prevent="dragging = true"
            @dragleave.prevent="dragging = false"
            @drop.prevent="onDrop"
          >
            <input ref="fileInput" type="file" accept=".mp4,.webm,.mov,video/mp4,video/webm,video/quicktime" hidden @change="onPick" />
            <template v-if="!selectedFile">
              <div class="drop-icon">🎬</div>
              <p class="drop-title">把视频拖到这里，或点击选择文件</p>
              <p class="drop-desc">支持 MP4 / WebM / MOV，不限文件大小；大文件上传需要更久，请保持页面打开</p>
            </template>
            <template v-else>
              <video v-if="previewUrl" :src="previewUrl" class="preview-video" controls preload="metadata" @click.stop @loadedmetadata="onPreviewMeta"></video>
              <p class="file-name">{{ selectedFile.name }} · {{ formatSize(selectedFile.size) }}</p>
              <div v-if="uploadState === 'uploading'" class="progress-track">
                <div class="progress-bar" :style="{ width: uploadPercent + '%' }"></div>
              </div>
              <p class="upload-status">
                <template v-if="uploadState === 'uploading'">上传中 {{ uploadPercent }}%{{ selectedFile.size > 200 * 1024 * 1024 ? '，大文件请耐心等待，不要关闭页面' : '' }}</template>
                <template v-else-if="uploadState === 'done'">✅ 上传完成，可以发布了</template>
                <template v-else-if="uploadState === 'error'">❌ {{ uploadError }}</template>
              </p>
            </template>
          </div>
          <div v-if="selectedFile" class="upload-actions">
            <button v-if="uploadState === 'error'" type="button" class="btn-tonal" @click="startUpload">重新上传</button>
            <button type="button" class="btn-tonal" :disabled="uploadState === 'uploading'" @click="removeFile">移除视频</button>
          </div>
          <p class="storage-tip">提示：本站为免费云部署，上传的视频存在临时磁盘，服务重启后可能丢失；重要视频建议同时保留本地原件。</p>
        </div>

        <div v-else>
          <input
            v-model="linkUrl"
            class="form-input"
            type="url"
            placeholder="例如 https://www.bilibili.com/video/BV... 或 https://.../video.mp4"
          />
          <p v-if="sourceInfo.label" class="source-tip" :class="{ ok: sourceInfo.type !== 'unknown', bad: sourceInfo.type === 'unknown' }">
            {{ sourceInfo.type === 'unknown' ? '⚠️' : '✅' }} {{ sourceInfo.label }}
          </p>
        </div>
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
import { ref, reactive, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
// ElMessage/ElMessageBox 由 unplugin-auto-import + ElementPlusResolver 按需注入（v2.6.0）
import { getCategories } from '../api/category'
import { publishVideo, uploadVideoFile } from '../api/social'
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

const mode = ref('upload')
const linkUrl = ref('')
const sourceInfo = computed(() => detectVideoSource(linkUrl.value))

// ---- 本地视频拖拽上传（v3.0.7）----
const fileInput = ref(null)
const dragging = ref(false)
const selectedFile = ref(null)
const previewUrl = ref('')
const uploadState = ref('idle') // idle | uploading | done | error
const uploadPercent = ref(0)
const uploadError = ref('')
const MAX_TECH_SIZE = 2 * 1024 * 1024 * 1024 // 2GB 技术上限，不设人为上限

const formatSize = (bytes) => {
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(0) + ' KB'
  if (bytes < 1024 * 1024 * 1024) return (bytes / 1024 / 1024).toFixed(1) + ' MB'
  return (bytes / 1024 / 1024 / 1024).toFixed(2) + ' GB'
}
const pickFile = () => {
  if (uploadState.value !== 'uploading') fileInput.value?.click()
}
const onPick = (e) => {
  const f = e.target.files?.[0]
  e.target.value = ''
  if (f) acceptFile(f)
}
const onDrop = (e) => {
  dragging.value = false
  const f = e.dataTransfer?.files?.[0]
  if (f) acceptFile(f)
}
const acceptFile = (file) => {
  const ok = /\.(mp4|webm|mov)$/i.test(file.name)
  if (!ok) {
    ElMessage.error('只支持 MP4 / WebM / MOV 格式的视频')
    return
  }
  if (file.size > MAX_TECH_SIZE) {
    ElMessage.error('文件超过 2GB 技术上限，无法上传')
    return
  }
  removePreview()
  selectedFile.value = file
  previewUrl.value = URL.createObjectURL(file)
  if (!form.title.trim()) {
    form.title = file.name.replace(/\.[^.]+$/, '').slice(0, 100)
  }
  startUpload()
}
const startUpload = async () => {
  if (!selectedFile.value) return
  uploadState.value = 'uploading'
  uploadPercent.value = 0
  uploadError.value = ''
  try {
    const res = await uploadVideoFile(selectedFile.value, (p) => { uploadPercent.value = p })
    if (res.success && res.data) {
      form.url = res.data
      uploadState.value = 'done'
      ElMessage.success('视频上传完成')
    } else {
      uploadState.value = 'error'
      uploadError.value = res.message || '上传失败，请重试'
    }
  } catch (err) {
    uploadState.value = 'error'
    uploadError.value = err?.response?.data?.message || '上传失败，请检查网络后重试'
  }
}
const removePreview = () => {
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
  previewUrl.value = ''
}
const removeFile = () => {
  removePreview()
  selectedFile.value = null
  form.url = ''
  uploadState.value = 'idle'
  uploadPercent.value = 0
  uploadError.value = ''
}
const onPreviewMeta = (e) => {
  const d = e.target.duration
  if (Number.isFinite(d) && d > 0 && !form.duration) form.duration = Math.round(d)
}
onBeforeUnmount(removePreview)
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
  if (mode.value === 'upload') {
    if (uploadState.value === 'uploading') {
      errorMessage.value = '视频还在上传中，请等上传完成再发布'
      return
    }
    if (!form.url) {
      errorMessage.value = '请先拖拽或选择本地视频并等待上传完成'
      return
    }
  } else {
    if (!linkUrl.value.trim()) {
      errorMessage.value = '请填写视频链接'
      return
    }
    if (sourceInfo.value.type === 'unknown') {
      errorMessage.value = '无法识别该链接，请粘贴 B站 / YouTube 链接或视频直链'
      return
    }
    form.url = linkUrl.value.trim()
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

/* v3.0.7 拖拽上传 */
.mode-tabs { display: flex; gap: 8px; margin-bottom: 14px; }
.mode-tab {
  flex: 1; min-height: 44px; border-radius: 999px; cursor: pointer;
  border: 1px solid var(--v3-line, var(--md-outline-variant));
  background: var(--md-surface-container-lowest); color: var(--md-on-surface);
  font-size: 15px; font-weight: 600; font-family: inherit; transition: all .2s;
}
.mode-tab.active { background: #c6f24e; color: #111110; border-color: #c6f24e; }
.drop-zone {
  border: 2px dashed var(--v3-line, var(--md-outline-variant)); border-radius: 20px;
  padding: 34px 20px; text-align: center; cursor: pointer; transition: all .2s;
  background: var(--md-surface-container-lowest);
}
.drop-zone:hover, .drop-zone.dragging { border-color: #a8d63a; background: rgba(198,242,78,.12); }
.drop-zone.done { border-style: solid; border-color: #a8d63a; }
.drop-icon { font-size: 40px; margin-bottom: 10px; }
.drop-title { font-size: 16px; font-weight: 700; color: var(--md-on-surface); margin-bottom: 6px; }
.drop-desc { font-size: 13px; color: var(--md-on-surface-variant); line-height: 1.6; }
.preview-video { width: 100%; max-height: 360px; border-radius: 14px; background: #000; margin-bottom: 12px; }
.file-name { font-size: 14px; font-weight: 600; color: var(--md-on-surface); word-break: break-all; }
.progress-track { height: 10px; border-radius: 999px; background: var(--md-surface-container); margin: 14px 0 8px; overflow: hidden; }
.progress-bar { height: 100%; border-radius: 999px; background: #c6f24e; transition: width .3s; }
.upload-status { font-size: 13px; color: var(--md-on-surface-variant); margin-top: 8px; }
.upload-actions { display: flex; gap: 10px; margin-top: 12px; }
.storage-tip { font-size: 12px; color: var(--md-on-surface-variant); margin-top: 10px; line-height: 1.6; }
@media (max-width: 640px) { .drop-zone { padding: 24px 14px; } }

</style>
