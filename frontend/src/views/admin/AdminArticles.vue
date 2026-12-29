<template>
  <div class="admin-articles">
    <div class="header">
      <h2>文章管理</h2>
      <button @click="showAddModal = true" class="add-btn">添加文章</button>
    </div>
    
    <el-table :data="articles" border style="width: 100%; margin-top: 20px;">
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="title" label="标题" min-width="280" show-overflow-tooltip />
      <el-table-column prop="categoryId" label="分类" width="120">
        <template #default="scope">
          {{ getCategoryName(scope.row.categoryId) }}
        </template>
      </el-table-column>
      <el-table-column prop="viewCount" label="浏览量" width="100" />
      <el-table-column prop="status" label="状态" width="100">
        <template #default="scope">
          <span :class="scope.row.status === 1 ? 'status-publish' : 'status-draft'">
            {{ scope.row.status === 1 ? '已发布' : '草稿' }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="创建时间" width="170" :formatter="fmtTime" />
      <el-table-column label="操作" width="180">
        <template #default="scope">
          <button @click="editArticle(scope.row)" class="action-btn edit-btn">编辑</button>
          <button @click="deleteArticle(scope.row.id)" class="action-btn delete-btn">删除</button>
        </template>
      </el-table-column>
    </el-table>
    
    <el-dialog title="添加/编辑文章" v-model="showAddModal" width="800px">
      <form @submit.prevent="saveArticle" class="article-form">
        <div class="form-item">
          <label>标题</label>
          <input v-model="form.title" type="text" placeholder="请输入标题" class="form-input" />
        </div>
        <div class="form-item">
          <label>分类</label>
          <select v-model="form.categoryId" class="form-input">
            <option value="">请选择分类</option>
            <option v-for="cat in categories" :key="cat.id" :value="cat.id">{{ cat.name }}</option>
          </select>
        </div>
        <div class="form-item">
          <label>标签</label>
          <div class="tags-container">
            <div class="selected-tags">
              <span 
                v-for="tag in selectedTags" 
                :key="tag.id" 
                class="selected-tag"
                :style="{ backgroundColor: tag.color + '20', color: tag.color, borderColor: tag.color }"
              >
                {{ tag.name }}
                <span class="remove-tag" @click.stop="removeTag(tag)">×</span>
              </span>
            </div>
            <div class="available-tags">
              <span 
                v-for="tag in availableTags" 
                :key="tag.id" 
                class="available-tag"
                :class="{ selected: isTagSelected(tag.id) }"
                :style="{ backgroundColor: tag.color + '20', color: tag.color, borderColor: tag.color }"
                @click="toggleTag(tag)"
              >
                {{ tag.name }}
              </span>
            </div>
            <div class="new-tag">
              <input v-model="newTagName" type="text" placeholder="输入新标签名" class="new-tag-input" @keyup.enter="addNewTag" />
              <button type="button" @click="addNewTag" class="add-tag-btn">添加标签</button>
            </div>
          </div>
        </div>
        <div class="form-item">
          <label>摘要</label>
          <textarea v-model="form.summary" placeholder="请输入摘要" class="form-input" rows="3"></textarea>
        </div>
        <div class="form-item">
          <label>封面图片</label>
          <div class="upload-section">
            <input type="file" id="cover-upload" class="upload-input" accept="image/*" @change="uploadCover" />
            <label for="cover-upload" class="upload-label">点击上传封面图片</label>
            <div v-if="form.coverImage" class="image-preview">
              <img :src="resolveMediaUrl(form.coverImage)" alt="封面预览" class="preview-img" loading="lazy" decoding="async" />
              <button type="button" @click="form.coverImage = ''" class="remove-img-btn">移除</button>
            </div>
          </div>
        </div>
        <div class="form-item">
          <label>内容</label>
          <textarea v-model="form.content" placeholder="请输入文章内容（支持HTML）" class="form-input content-textarea" rows="8"></textarea>
          <div class="content-toolbar">
            <button type="button" class="toolbar-btn" @click="insertImage">插入图片</button>
          </div>
        </div>
        <div class="form-item">
          <label>状态</label>
          <select v-model="form.status" class="form-input">
            <option :value="1">已发布</option>
            <option :value="0">草稿</option>
          </select>
        </div>
        <div class="form-actions">
          <button type="button" @click="showAddModal = false" class="cancel-btn">取消</button>
          <button type="submit" class="submit-btn">保存</button>
        </div>
      </form>
    </el-dialog>

    <input type="file" id="content-image-upload" class="hidden-upload" accept="image/*" @change="uploadContentImage" />
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { getArticles, createArticle, updateArticle, deleteArticle as apiDeleteArticle, uploadImage } from '../../api/article'
import { getCategories } from '../../api/category'
import { getAllTags, createTag, bindTags } from '../../api/tag'
import { formatDateTime, resolveMediaUrl } from '../../utils'
const fmtTime = (_row, _col, value) => formatDateTime(value)

const articles = ref([])
const categories = ref([])
const tags = ref([])
const showAddModal = ref(false)
const newTagName = ref('')

const form = ref({
  id: null,
  title: '',
  categoryId: null,
  summary: '',
  coverImage: '',
  content: '',
  status: 1
})

const selectedTags = ref([])

const availableTags = computed(() => {
  const selectedIds = selectedTags.value.map(t => t.id)
  return tags.value.filter(t => !selectedIds.includes(t.id))
})

onMounted(() => {
  loadArticles()
  loadCategories()
  loadTags()
})

const loadArticles = async () => {
  try {
    const res = await getArticles({ page: 1, size: 100, full: 1 })
    if (res.success) {
      articles.value = res.data
    }
  } catch (err) {
    console.error('加载文章失败:', err)
  }
}

const loadCategories = async () => {
  try {
    const res = await getCategories()
    if (res.success) {
      categories.value = res.data
    }
  } catch (err) {
    console.error('加载分类失败:', err)
  }
}

const loadTags = async () => {
  try {
    const res = await getAllTags()
    if (res.success) {
      tags.value = res.data
    }
  } catch (err) {
    console.error('加载标签失败:', err)
  }
}

const getCategoryName = (categoryId) => {
  const category = categories.value.find(c => c.id === categoryId)
  return category ? category.name : '未分类'
}

const isTagSelected = (tagId) => {
  return selectedTags.value.some(t => t.id === tagId)
}

const toggleTag = (tag) => {
  const index = selectedTags.value.findIndex(t => t.id === tag.id)
  if (index > -1) {
    selectedTags.value.splice(index, 1)
  } else {
    selectedTags.value.push(tag)
  }
}

const removeTag = (tag) => {
  const index = selectedTags.value.findIndex(t => t.id === tag.id)
  if (index > -1) {
    selectedTags.value.splice(index, 1)
  }
}

const addNewTag = async () => {
  if (!newTagName.value.trim()) return
  
  const colors = ['#111110', '#5a7d00', '#0f766e', '#7c3aed', '#c2410c', '#be185d', '#1d4ed8', '#a16207']
  const color = colors[Math.floor(Math.random() * colors.length)]
  
  try {
    const res = await createTag({ name: newTagName.value, color })
    if (res.success) {
      tags.value.push(res.data)
      selectedTags.value.push(res.data)
      newTagName.value = ''
    }
  } catch (err) {
    console.error('创建标签失败:', err)
  }
}

const uploadCover = async (event) => {
  const file = event.target.files[0]
  if (!file) return
  
  try {
    const res = await uploadImage(file)
    if (res.success) {
      form.value.coverImage = res.data
    } else {
      alert(res.message)
    }
  } catch (err) {
    console.error('上传封面失败:', err)
  }
}

const insertImage = () => {
  document.getElementById('content-image-upload').click()
}

const uploadContentImage = async (event) => {
  const file = event.target.files[0]
  if (!file) return
  
  try {
    const res = await uploadImage(file)
    if (res.success) {
      const imageUrl = res.data
      form.value.content += `<img src="${imageUrl}" style="max-width: 100%;" loading="lazy" decoding="async" />`
    } else {
      alert(res.message)
    }
  } catch (err) {
    console.error('上传图片失败:', err)
  }
}

const editArticle = async (article) => {
  form.value = {
    id: article.id,
    title: article.title,
    categoryId: article.categoryId,
    summary: article.summary,
    coverImage: article.coverImage || '',
    content: article.content,
    status: article.status
  }
  
  selectedTags.value = []
  try {
    const res = await getAllTags()
    if (res.success) {
      tags.value = res.data
    }
  } catch (err) {
    console.error('加载标签失败:', err)
  }
  
  showAddModal.value = true
}

const saveArticle = async () => {
  if (!form.value.title) {
    alert('请输入标题')
    return
  }
  
  try {
    let res
    if (form.value.id) {
      res = await updateArticle(form.value.id, form.value)
    } else {
      res = await createArticle(form.value)
    }
    
    if (res.success) {
      const articleId = form.value.id || 1
      const tagIds = selectedTags.value.map(t => t.id)
      await bindTags(articleId, tagIds)
      
      showAddModal.value = false
      form.value = { id: null, title: '', categoryId: null, summary: '', coverImage: '', content: '', status: 1 }
      selectedTags.value = []
      loadArticles()
    } else {
      alert(res.message)
    }
  } catch (err) {
    console.error('保存失败:', err)
  }
}

const deleteArticle = async (id) => {
  if (!confirm('确定要删除这篇文章吗？')) return
  
  try {
    const res = await apiDeleteArticle(id)
    if (res.success) {
      loadArticles()
    } else {
      alert(res.message)
    }
  } catch (err) {
    console.error('删除失败:', err)
  }
}
</script>

<style scoped>
.admin-articles {
  background: var(--md-surface-container-low);
  padding: 20px;
  border-radius: 10px;
}

.header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.add-btn {
  background: var(--v3-accent);
  color: #111110;
  padding: 10px 20px;
  border: none;
  border-radius: 8px;
  cursor: pointer;
}

.add-btn:hover {
  background: #aede3a;
}

.status-publish {
  color: var(--md-success);
  font-weight: bold;
}

.status-draft {
  color: var(--md-warning);
  font-weight: bold;
}

.action-btn {
  padding: 5px 12px;
  border: none;
  border-radius: 5px;
  cursor: pointer;
  margin-right: 5px;
  font-size: 13px;
}

.edit-btn {
  background: var(--v3-ink);
  color: var(--v3-bg);
}

.delete-btn {
  background: #d92d20;
  color: white;
}

.article-form {
  display: flex;
  flex-direction: column;
  gap: 15px;
}

.form-item {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.form-item label {
  font-size: 14px;
  color: var(--v3-muted);
}

.form-input {
  padding: 10px 15px;
  border: 1px solid var(--v3-line);
  border-radius: 8px;
  font-size: 14px;
}

.content-textarea {
  font-family: monospace;
  min-height: 200px;
}

.content-toolbar {
  display: flex;
  gap: 10px;
  margin-top: 10px;
}

.toolbar-btn {
  padding: 8px 15px;
  background: var(--v3-soft);
  border: none;
  border-radius: 5px;
  cursor: pointer;
  font-size: 13px;
}

.tags-container {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.selected-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.selected-tag {
  display: flex;
  align-items: center;
  gap: 5px;
  padding: 5px 10px;
  border-radius: 20px;
  border: 1px solid;
  font-size: 13px;
}

.remove-tag {
  cursor: pointer;
  font-size: 18px;
  font-weight: bold;
}

.available-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.available-tag {
  padding: 5px 10px;
  border-radius: 20px;
  border: 1px solid;
  font-size: 13px;
  cursor: pointer;
  opacity: 0.6;
}

.available-tag:hover,
.available-tag.selected {
  opacity: 1;
}

.new-tag {
  display: flex;
  gap: 10px;
}

.new-tag-input {
  flex: 1;
  padding: 8px 12px;
  border: 1px solid var(--v3-line);
  border-radius: 5px;
  font-size: 13px;
}

.add-tag-btn {
  padding: 8px 15px;
  background: var(--v3-accent);
  color: #111110;
  border: none;
  border-radius: 5px;
  cursor: pointer;
  font-size: 13px;
}

.upload-section {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.upload-input {
  display: none;
}

.upload-label {
  display: inline-block;
  padding: 10px 20px;
  background: var(--v3-soft);
  border: 1px dashed var(--v3-line);
  border-radius: 8px;
  cursor: pointer;
  text-align: center;
}

.image-preview {
  display: flex;
  align-items: center;
  gap: 15px;
}

.preview-img {
  width: 150px;
  height: 100px;
  object-fit: cover;
  border-radius: 8px;
}

.remove-img-btn {
  padding: 5px 12px;
  background: #d92d20;
  color: white;
  border: none;
  border-radius: 5px;
  cursor: pointer;
  font-size: 13px;
}

.hidden-upload {
  display: none;
}

.form-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 20px;
}

.cancel-btn {
  padding: 10px 20px;
  border: 1px solid var(--v3-line);
  border-radius: 8px;
  cursor: pointer;
}

.submit-btn {
  background: var(--v3-accent);
  color: #111110;
  padding: 10px 20px;
  border: none;
  border-radius: 8px;
  cursor: pointer;
}

/* v3.0.0 后台统一 */
button { border-radius: 999px !important; font-family: inherit; }
input, select, textarea { border-radius: 12px !important; background: var(--v3-card); color: var(--v3-ink); }

</style>