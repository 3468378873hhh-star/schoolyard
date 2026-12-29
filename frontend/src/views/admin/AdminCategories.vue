<template>
  <div class="admin-categories">
    <div class="header">
      <h2>分类管理</h2>
      <button @click="showAddModal = true" class="add-btn">添加分类</button>
    </div>
    
    <el-table :data="categories" border style="width: 100%; margin-top: 20px;">
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="name" label="分类名称" min-width="160" show-overflow-tooltip />
      <el-table-column prop="description" label="描述" min-width="220" show-overflow-tooltip />
      <el-table-column prop="sortOrder" label="排序" width="100" />
      <el-table-column prop="createdAt" label="创建时间" width="170" :formatter="fmtTime" />
      <el-table-column label="操作" width="180">
        <template #default="scope">
          <button @click="editCategory(scope.row)" class="action-btn edit-btn">编辑</button>
          <button @click="deleteCategory(scope.row.id)" class="action-btn delete-btn">删除</button>
        </template>
      </el-table-column>
    </el-table>
    
    <el-dialog title="添加/编辑分类" v-model="showAddModal" width="400px">
      <form @submit.prevent="saveCategory" class="category-form">
        <div class="form-item">
          <label>分类名称</label>
          <input v-model="form.name" type="text" placeholder="请输入分类名称" class="form-input" />
        </div>
        <div class="form-item">
          <label>描述</label>
          <input v-model="form.description" type="text" placeholder="请输入描述" class="form-input" />
        </div>
        <div class="form-item">
          <label>排序</label>
          <input v-model="form.sortOrder" type="number" placeholder="请输入排序序号" class="form-input" />
        </div>
        <div class="form-actions">
          <button type="button" @click="showAddModal = false" class="cancel-btn">取消</button>
          <button type="submit" class="submit-btn">保存</button>
        </div>
      </form>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getCategories, createCategory, updateCategory, deleteCategory as apiDeleteCategory } from '../../api/category'
import { formatDateTime } from '../../utils'
const fmtTime = (_row, _col, value) => formatDateTime(value)

const categories = ref([])
const showAddModal = ref(false)
const form = ref({
  id: null,
  name: '',
  description: '',
  sortOrder: 0
})

onMounted(() => {
  loadCategories()
})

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

const editCategory = (category) => {
  form.value = {
    id: category.id,
    name: category.name,
    description: category.description,
    sortOrder: category.sortOrder
  }
  showAddModal.value = true
}

const saveCategory = async () => {
  if (!form.value.name) {
    alert('请输入分类名称')
    return
  }
  
  try {
    let res
    if (form.value.id) {
      res = await updateCategory(form.value.id, form.value)
    } else {
      res = await createCategory(form.value)
    }
    
    if (res.success) {
      showAddModal.value = false
      form.value = { id: null, name: '', description: '', sortOrder: 0 }
      loadCategories()
    } else {
      alert(res.message)
    }
  } catch (err) {
    console.error('保存失败:', err)
  }
}

const deleteCategory = async (id) => {
  if (!confirm('确定要删除这个分类吗？')) return
  
  try {
    const res = await apiDeleteCategory(id)
    if (res.success) {
      loadCategories()
    } else {
      alert(res.message)
    }
  } catch (err) {
    console.error('删除失败:', err)
  }
}
</script>

<style scoped>
.admin-categories {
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

.category-form {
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