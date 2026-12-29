<template>
  <div class="write-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">✍️ 写文章</h1>
        <p class="page-subtitle">
          内容会自动保存为草稿
          <span v-if="lastSavedAt" class="saved-tip">· 已于 {{ lastSavedAt }} 自动保存</span>
        </p>
      </div>
      <button class="btn-tonal" @click="draftBoxOpen = !draftBoxOpen">
        🗂️ 草稿箱（{{ drafts.length }}）
      </button>
    </div>

    <!-- 草稿箱 -->
    <section v-if="draftBoxOpen" class="draft-box md-card">
      <div class="draft-box-head">
        <h2>草稿箱</h2>
        <button class="btn-primary small" @click="saveAsNewDraft">保存当前为新草稿</button>
      </div>
      <div v-if="drafts.length" class="draft-list">
        <article v-for="draft in drafts" :key="draft.id" class="draft-item" :class="{ current: draft.id === currentDraftId }">
          <div class="draft-main">
            <div class="draft-title">{{ draft.title || '（无标题草稿）' }}</div>
            <div class="draft-meta">
              {{ formatTime(draft.updatedAt) }} 更新
              <span v-if="draft.id === currentDraftId" class="current-badge">正在编辑</span>
            </div>
            <p v-if="draft.summary || draft.content" class="draft-preview">{{ draft.summary || stripHtml(draft.content) }}</p>
          </div>
          <div class="draft-actions">
            <button class="btn-tonal small" @click="openDraft(draft)">打开</button>
            <button class="btn-outline small danger" @click="deleteDraft(draft.id)">删除</button>
          </div>
        </article>
      </div>
      <p v-else class="empty-tip small">草稿箱是空的，写点什么就会自动保存进来</p>
    </section>

    <form class="write-card md-card" @submit.prevent="handlePublish">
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
        <span class="polish-tip">标题、摘要、正文一键润色，可预览对比再应用</span>
      </div>

      <div class="form-item">
        <input
          v-model="form.title"
          class="title-input"
          type="text"
          maxlength="120"
          placeholder="请输入文章标题"
        />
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
          <label class="form-label">封面图（可选，推荐上传到本站）</label>
          <div
            class="cover-drop"
            :class="{ dragging: coverDragging, uploading: coverUploading }"
            role="button"
            tabindex="0"
            aria-label="上传封面图：点击选择或拖拽图片到这里"
            @click="coverInputRef?.click()"
            @keydown.enter.prevent="coverInputRef?.click()"
            @dragover.prevent="coverDragging = true"
            @dragleave="coverDragging = false"
            @drop.prevent="onCoverDrop"
          >
            <input
              ref="coverInputRef"
              type="file"
              accept="image/jpeg,image/png,image/gif,image/webp"
              class="cover-file-input"
              @change="onCoverPick"
            />
            <template v-if="coverUploading">
              <span class="cover-drop-icon">⏳</span>
              <span>{{ coverCompressing ? '正在压缩图片…' : `正在上传… ${coverProgress}%` }}</span>
              <span class="cover-progress"><i :style="{ width: coverProgress + '%' }"></i></span>
            </template>
            <template v-else>
              <span class="cover-drop-icon">🖼️</span>
              <span>点击上传或把图片拖到这里</span>
              <span class="cover-drop-hint">自动等比压缩（最长边 1600px），支持 jpg / png / gif / webp，最大 10MB</span>
            </template>
          </div>
          <p v-if="coverError" class="cover-failed">
            {{ coverError }}
            <button v-if="lastCoverFile" type="button" class="cover-retry" @click="retryCoverUpload">重试上传</button>
          </p>
          <p class="cover-storage-note">
            上传到本站优先于外链（外链可能加载失败或被防盗链）。
            注意：线上未配置对象存储时，上传文件保存在服务器本地，服务重启或重新部署后可能丢失；
            配置方法见项目 README「对象存储开通步骤」。
          </p>
          <label class="form-label cover-url-label" for="cover-url-input">或填写封面图外链 URL（备选）</label>
          <input id="cover-url-input" v-model="form.coverImage" class="form-input" type="url" placeholder="https://... 图片链接（备选）" />
        </div>
      </div>

      <div v-if="form.coverImage" class="cover-preview">
        <img :src="resolveMediaUrl(form.coverImage)" alt="封面预览" loading="lazy" decoding="async" @error="coverFailed = true" @load="coverFailed = false" />
        <button type="button" class="cover-remove" @click="removeCover">移除封面</button>
        <p v-if="coverFailed" class="cover-failed">封面图加载失败，请检查链接或重新上传</p>
      </div>

      <div class="form-item">
        <label class="form-label">摘要</label>
        <textarea v-model="form.summary" class="form-input form-textarea" rows="2" maxlength="300" placeholder="一两句话概括这篇文章（可选，留空将自动截取正文）"></textarea>
      </div>

      <div class="form-item">
        <label class="form-label">正文</label>
        <textarea
          v-model="form.content"
          class="form-input content-input"
          rows="16"
          placeholder="在这里写下你的故事...&#10;&#10;支持简单 HTML，例如 <p>段落</p>、<strong>加粗</strong>、<h3>小标题</h3>、<br> 换行；纯文本也可以直接发布。"
        ></textarea>
        <div class="content-meta">
          <span>{{ wordCount }} 字</span>
          <button type="button" class="preview-toggle" @click="previewOpen = !previewOpen">
            {{ previewOpen ? '收起预览' : '预览效果' }}
          </button>
        </div>
        <div v-if="previewOpen" class="content-preview" v-html="previewHtml"></div>
      </div>

      <p v-if="errorMessage" class="error-tip">{{ errorMessage }}</p>

      <div class="form-actions">
        <button type="button" class="btn-tonal" @click="saveDraftNow(true)">保存草稿</button>
        <button type="submit" class="btn-primary" :disabled="publishing || coverUploading">
          {{ publishing ? '发布中...' : '发布文章' }}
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
import { ref, reactive, computed, onMounted, onUnmounted, watch } from 'vue'
import { useRouter } from 'vue-router'
// ElMessage/ElMessageBox 由 unplugin-auto-import + ElementPlusResolver 按需注入（v2.6.0）
import { getCategories } from '../api/category'
import TextPolishPanel from '../components/TextPolishPanel.vue'
import { createArticle, uploadImage } from '../api/article'
import { getCurrentUser, formatTime, debounce, escapeHtml, sanitizeHtml, resolveMediaUrl } from '../utils'

const router = useRouter()
const currentUser = ref(getCurrentUser())
const categories = ref([])
const drafts = ref([])
const currentDraftId = ref(null)
const draftBoxOpen = ref(false)
const previewOpen = ref(false)
const publishing = ref(false)
const errorMessage = ref('')
const lastSavedAt = ref('')
const coverFailed = ref(false)
const coverInputRef = ref(null)
const coverDragging = ref(false)
const coverUploading = ref(false)
const coverCompressing = ref(false)
const coverProgress = ref(0)
const coverError = ref('')
const lastCoverFile = ref(null)
const published = ref(false)
const polishOpen = ref(false)
const polishBackup = ref(null)

const polishFields = computed(() => [
  { key: 'title', label: '文章标题', value: form.title },
  { key: 'summary', label: '摘要', value: form.summary },
  { key: 'content', label: '正文', value: form.content }
])

const applyPolish = (applied) => {
  polishBackup.value = {
    title: form.title,
    summary: form.summary,
    content: form.content
  }
  if (applied.title) form.title = applied.title.slice(0, 120)
  if (applied.summary) form.summary = applied.summary.slice(0, 300)
  if (applied.content) form.content = applied.content
}

const undoPolish = () => {
  if (!polishBackup.value) return
  form.title = polishBackup.value.title
  form.summary = polishBackup.value.summary
  form.content = polishBackup.value.content
  polishBackup.value = null
  ElMessage.success('已恢复优化前的原文')
}

const form = reactive({
  title: '',
  categoryId: null,
  summary: '',
  content: '',
  coverImage: ''
})

const draftKey = computed(() => `campus-blog-drafts-${currentUser.value?.id ?? 'guest'}`)

const wordCount = computed(() => stripHtml(form.content).replace(/\s/g, '').length)

// 预览：含 HTML 标签时按 HTML 渲染，纯文本转义后按段落展示
const previewHtml = computed(() => {
  const content = form.content || ''
  if (/<[a-z][\s\S]*>/i.test(content)) return sanitizeHtml(content)
  return content
    .split(/\n{2,}/)
    .map((p) => `<p>${escapeHtml(p).replace(/\n/g, '<br>')}</p>`)
    .join('')
})

function stripHtml(html) {
  return String(html || '').replace(/<[^>]+>/g, '').trim()
}

const loadDrafts = () => {
  try {
    const raw = localStorage.getItem(draftKey.value)
    drafts.value = raw ? JSON.parse(raw) : []
    if (!Array.isArray(drafts.value)) drafts.value = []
  } catch {
    drafts.value = []
  }
}

const persistDrafts = () => {
  try {
    localStorage.setItem(draftKey.value, JSON.stringify(drafts.value))
  } catch (err) {
    console.error('保存草稿失败:', err)
  }
}

const isFormEmpty = () =>
  !form.title.trim() && !form.content.trim() && !form.summary.trim() && !form.coverImage.trim()

const applyDraftToForm = (draft) => {
  form.title = draft.title || ''
  form.categoryId = draft.categoryId ?? null
  form.summary = draft.summary || ''
  form.content = draft.content || ''
  form.coverImage = draft.coverImage || ''
  currentDraftId.value = draft.id
}

/** 把当前内容写入草稿（更新当前草稿或新建），返回是否保存 */
const saveDraftNow = (notify = false) => {
  if (published.value) return false
  if (isFormEmpty()) {
    if (notify) ElMessage.info('内容为空，无需保存')
    return false
  }
  const now = Date.now()
  const payload = {
    title: form.title,
    categoryId: form.categoryId,
    summary: form.summary,
    content: form.content,
    coverImage: form.coverImage,
    updatedAt: now
  }
  const existing = drafts.value.find((d) => d.id === currentDraftId.value)
  if (existing) {
    Object.assign(existing, payload)
  } else {
    const draft = { id: `draft-${now}`, ...payload }
    drafts.value.unshift(draft)
    currentDraftId.value = draft.id
  }
  // 按更新时间倒序
  drafts.value.sort((a, b) => b.updatedAt - a.updatedAt)
  persistDrafts()
  lastSavedAt.value = new Date(now).toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit', second: '2-digit' })
  if (notify) ElMessage.success('草稿已保存')
  return true
}

const saveAsNewDraft = () => {
  if (isFormEmpty()) {
    ElMessage.info('内容为空，先写点什么吧')
    return
  }
  currentDraftId.value = null
  saveDraftNow(true)
}

const openDraft = async (draft) => {
  if (draft.id === currentDraftId.value) {
    draftBoxOpen.value = false
    return
  }
  if (!isFormEmpty()) {
    saveDraftNow(false)
  }
  applyDraftToForm(draft)
  draftBoxOpen.value = false
  ElMessage.success('已打开草稿')
}

const deleteDraft = async (id) => {
  try {
    await ElMessageBox.confirm('确定要删除这篇草稿吗？删除后无法恢复。', '删除草稿', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch {
    return
  }
  drafts.value = drafts.value.filter((d) => d.id !== id)
  persistDrafts()
  if (currentDraftId.value === id) currentDraftId.value = null
  ElMessage.success('草稿已删除')
}

// 自动保存：输入防抖 1 秒
const autoSave = debounce(() => saveDraftNow(false), 1000)
watch(form, () => autoSave(), { deep: true })

// ---- 封面上传（v2.7.0）：前端 Canvas 等比压缩后上传本站，失败可重试 ----
const compressImage = (file) =>
  new Promise((resolve, reject) => {
    // GIF 动图压缩会丢动画帧，原样上传（后端仍校验尺寸/魔数）
    if (file.type === 'image/gif') {
      resolve(file)
      return
    }
    const url = URL.createObjectURL(file)
    const img = new Image()
    img.onload = () => {
      URL.revokeObjectURL(url)
      const maxSide = 1600
      const scale = Math.min(1, maxSide / Math.max(img.naturalWidth, img.naturalHeight))
      if (scale >= 1 && file.size <= 800 * 1024) {
        resolve(file)
        return
      }
      const canvas = document.createElement('canvas')
      canvas.width = Math.max(1, Math.round(img.naturalWidth * scale))
      canvas.height = Math.max(1, Math.round(img.naturalHeight * scale))
      const ctx = canvas.getContext('2d')
      if (!ctx) {
        resolve(file)
        return
      }
      // JPEG 无透明通道，先铺白底避免透明 PNG 转 JPEG 变黑
      ctx.fillStyle = '#ffffff'
      ctx.fillRect(0, 0, canvas.width, canvas.height)
      ctx.drawImage(img, 0, 0, canvas.width, canvas.height)
      const tryType = (type, ext) =>
        canvas.toBlob(
          (blob) => {
            if (blob) {
              resolve(new File([blob], `cover.${ext}`, { type }))
            } else if (type !== 'image/jpeg') {
              tryType('image/jpeg', 'jpg')
            } else {
              resolve(file)
            }
          },
          type,
          0.85
        )
      // 优先 webp（体积更小），不支持时回退 jpeg
      tryType('image/webp', 'webp')
    }
    img.onerror = () => {
      URL.revokeObjectURL(url)
      reject(new Error('图片无法识别，请换一张图片'))
    }
    img.src = url
  })

const uploadCover = async (file) => {
  if (!file || coverUploading.value) return
  if (!file.type.startsWith('image/')) {
    coverError.value = '请选择图片文件（jpg / png / gif / webp）'
    return
  }
  if (file.size > 10 * 1024 * 1024) {
    coverError.value = '图片不能超过 10MB，请压缩后再上传'
    return
  }
  lastCoverFile.value = file
  coverError.value = ''
  coverUploading.value = true
  coverCompressing.value = true
  coverProgress.value = 0
  try {
    const compressed = await compressImage(file)
    coverCompressing.value = false
    const res = await uploadImage(compressed, (percent) => {
      coverProgress.value = percent
    })
    if (res.success && res.data) {
      form.coverImage = res.data
      coverFailed.value = false
      lastCoverFile.value = null
      ElMessage.success(
        res.storage === 's3' ? '封面已上传到对象存储' : '封面已上传到本站'
      )
    } else {
      coverError.value = res.message || '封面上传失败，请重试'
    }
  } catch (err) {
    coverError.value =
      err?.response?.data?.message || err?.message || '封面上传失败，请检查网络后重试'
  } finally {
    coverUploading.value = false
    coverCompressing.value = false
  }
}

const onCoverPick = (e) => {
  const file = e.target.files?.[0]
  e.target.value = ''
  uploadCover(file)
}

const onCoverDrop = (e) => {
  coverDragging.value = false
  uploadCover(e.dataTransfer?.files?.[0])
}

const retryCoverUpload = () => uploadCover(lastCoverFile.value)

const removeCover = () => {
  form.coverImage = ''
  coverFailed.value = false
  coverError.value = ''
  lastCoverFile.value = null
}

const loadCategories = async () => {
  try {
    const res = await getCategories()
    if (res.success) categories.value = res.data || []
  } catch (err) {
    console.error('加载分类失败:', err)
  }
}

const handlePublish = async () => {
  errorMessage.value = ''
  if (!currentUser.value) {
    ElMessage.warning('请先登录后再写文章')
    router.push('/login')
    return
  }
  if (!form.title.trim()) {
    errorMessage.value = '请填写文章标题'
    return
  }
  if (!form.content.trim()) {
    errorMessage.value = '请填写文章正文'
    return
  }

  // 纯文本正文自动转成段落 HTML，含标签的保持原样
  let content = form.content.trim()
  if (!/<[a-z][\s\S]*>/i.test(content)) {
    content = content
      .split(/\n{2,}/)
      .map((p) => `<p>${escapeHtml(p).replace(/\n/g, '<br>')}</p>`)
      .join('')
  }
  const summary = form.summary.trim() || stripHtml(form.content).slice(0, 120)

  publishing.value = true
  try {
    const res = await createArticle({
      title: form.title.trim(),
      content,
      summary,
      categoryId: form.categoryId,
      authorId: currentUser.value.id,
      coverImage: form.coverImage.trim() || null,
      status: 1
    })
    if (res.success) {
      published.value = true
      // 发布成功后清掉当前草稿
      if (currentDraftId.value) {
        drafts.value = drafts.value.filter((d) => d.id !== currentDraftId.value)
        persistDrafts()
        currentDraftId.value = null
      }
      ElMessage.success('文章发布成功')
      router.push('/')
    } else {
      errorMessage.value = res.message || '发布失败，请稍后再试'
      ElMessage.error(errorMessage.value)
    }
  } catch (err) {
    errorMessage.value = err?.response?.data?.message || '发布失败，请检查网络后重试'
    ElMessage.error(errorMessage.value)
  } finally {
    publishing.value = false
  }
}

onMounted(() => {
  if (!currentUser.value) {
    ElMessage.warning('请先登录后再写文章')
    router.push('/login')
    return
  }
  loadCategories()
  loadDrafts()
  // 恢复最近一篇草稿继续编辑
  if (drafts.value.length) {
    applyDraftToForm(drafts.value[0])
  }
})

onUnmounted(() => {
  // 离开页面前把未落盘的内容存好（已发布的不要再存回草稿箱）
  if (!published.value) saveDraftNow(false)
})
</script>

<style scoped>
.write-page {
  max-width: 860px;
  margin: 0 auto;
}
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}
.saved-tip {
  color: var(--md-primary);
}
.draft-box {
  margin-bottom: 22px;
  padding: 22px;
}
.draft-box-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  margin-bottom: 16px;
}
.draft-box-head h2 {
  font-size: 18px;
  color: var(--md-on-surface);
}
.draft-list {
  display: grid;
  gap: 12px;
}
.draft-item {
  display: flex;
  gap: 16px;
  align-items: flex-start;
  background: var(--md-surface-container-lowest);
  border: 1px solid var(--md-outline-variant);
  border-radius: var(--md-radius-lg);
  padding: 16px 18px;
}
.draft-item.current {
  border-color: var(--md-primary);
}
.draft-main {
  flex: 1;
  min-width: 0;
}
.draft-title {
  font-weight: 700;
  font-size: 15px;
  color: var(--md-on-surface);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.draft-meta {
  font-size: 12px;
  color: var(--md-on-surface-variant);
  margin-top: 4px;
  display: flex;
  align-items: center;
  gap: 8px;
}
.current-badge {
  background: var(--md-primary-container);
  color: var(--md-on-primary-container);
  padding: 1px 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 700;
}
.draft-preview {
  margin-top: 8px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--md-on-surface-variant);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.draft-actions {
  flex: none;
  display: flex;
  gap: 8px;
}
.btn-outline.danger {
  color: var(--md-error);
  border-color: var(--md-error);
}
.empty-tip.small {
  padding: 20px;
}
.write-card {
  padding: 30px;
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
.form-item {
  margin-bottom: 20px;
}
.form-row {
  display: grid;
  grid-template-columns: 1fr 1.4fr;
  gap: 18px;
}
.form-label {
  display: block;
  font-size: 14px;
  font-weight: 600;
  color: var(--md-on-surface);
  margin-bottom: 8px;
}
.title-input {
  width: 100%;
  border: none;
  border-bottom: 2px solid var(--md-outline-variant);
  background: transparent;
  font-size: 26px;
  font-weight: 700;
  color: var(--md-on-surface);
  padding: 10px 2px;
  outline: none;
  font-family: inherit;
  transition: border-color 0.2s;
}
.title-input:focus {
  border-bottom-color: var(--md-primary);
}
.title-input::placeholder {
  color: var(--md-outline);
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
.cover-drop {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 26px 16px;
  border: 2px dashed var(--md-outline-variant);
  border-radius: var(--md-radius-lg);
  background: var(--md-surface-container-low);
  color: var(--md-on-surface-variant);
  font-size: 14px;
  text-align: center;
  cursor: pointer;
  transition: border-color var(--md-motion-fast), background-color var(--md-motion-fast),
    transform var(--md-motion-fast);
  -webkit-tap-highlight-color: transparent;
  touch-action: manipulation;
}
.cover-drop:hover, .cover-drop.dragging {
  border-color: var(--md-primary);
  background: var(--md-primary-container);
  color: var(--md-on-primary-container);
}
.cover-drop:active { transform: scale(0.99); }
.cover-drop.uploading { cursor: progress; }
.cover-drop-icon { font-size: 28px; }
.cover-drop-hint { font-size: 12px; opacity: 0.85; }
.cover-file-input { display: none; }
.cover-progress {
  width: min(280px, 80%);
  height: 6px;
  border-radius: 999px;
  background: var(--md-surface-container-highest);
  overflow: hidden;
}
.cover-progress i {
  display: block;
  height: 100%;
  background: var(--md-primary);
  border-radius: 999px;
  transition: width 0.2s ease;
}
.cover-storage-note {
  font-size: 12px;
  line-height: 1.6;
  color: var(--md-on-surface-variant);
  margin-top: 8px;
}
.cover-url-label { margin-top: 14px; }
.cover-retry {
  border: none;
  background: transparent;
  color: var(--md-primary);
  font-weight: 700;
  cursor: pointer;
  font-family: inherit;
  padding: 4px 6px;
}
.cover-preview {
  position: relative;
  margin-bottom: 20px;
}
.cover-remove {
  position: absolute;
  top: 10px;
  right: 10px;
  border: none;
  border-radius: var(--md-radius-full);
  padding: 8px 14px;
  min-height: 40px;
  background: rgba(10, 10, 10, 0.62);
  color: #fff;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  font-family: inherit;
  backdrop-filter: blur(6px);
}
.cover-remove:active { transform: scale(0.95); }
.cover-preview img {
  width: 100%;
  max-height: 260px;
  object-fit: cover;
  border-radius: var(--md-radius-lg);
}
.cover-failed {
  font-size: 13px;
  color: var(--md-error);
  margin-top: 6px;
}
.content-input {
  line-height: 1.8;
  resize: vertical;
}
.content-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 8px;
  font-size: 13px;
  color: var(--md-on-surface-variant);
}
.preview-toggle {
  border: none;
  background: transparent;
  color: var(--md-primary);
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  font-family: inherit;
}
.content-preview {
  margin-top: 14px;
  background: var(--md-surface-container);
  border-radius: var(--md-radius-lg);
  padding: 22px;
  line-height: 1.85;
  color: var(--md-on-surface);
  font-size: 15px;
  word-break: break-word;
}
.content-preview :deep(p) {
  margin-bottom: 14px;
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
@media (max-width: 640px) {
  .form-row {
    grid-template-columns: 1fr;
  }
  .write-card {
    padding: 20px;
  }
  .title-input {
    font-size: 21px;
  }
  .draft-item {
    flex-direction: column;
  }
}

/* v3.0.0 */ .write-page, .editor-page { color: var(--v3-ink); }
input, textarea, select { border-color: var(--v3-line); }

</style>
