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
          <label class="form-label">封面图 URL（可选）</label>
          <input v-model="form.coverImage" class="form-input" type="url" placeholder="https://... 图片链接" />
        </div>
      </div>

      <div v-if="form.coverImage" class="cover-preview">
        <img :src="form.coverImage" alt="封面预览" loading="lazy" decoding="async" @error="coverFailed = true" @load="coverFailed = false" />
        <p v-if="coverFailed" class="cover-failed">封面图加载失败，请检查链接</p>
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
        <button type="submit" class="btn-primary" :disabled="publishing">
          {{ publishing ? '发布中...' : '发布文章' }}
        </button>
      </div>
    </form>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onUnmounted, watch } from 'vue'
import { useRouter } from 'vue-router'
// ElMessage/ElMessageBox 由 unplugin-auto-import + ElementPlusResolver 按需注入（v2.6.0）
import { getCategories } from '../api/category'
import { createArticle } from '../api/article'
import { getCurrentUser, formatTime, debounce, escapeHtml, sanitizeHtml } from '../utils'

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
const published = ref(false)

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
.cover-preview {
  margin-bottom: 20px;
}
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
</style>
