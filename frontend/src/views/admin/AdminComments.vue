<template>
  <div class="admin-comments">
    <div class="header">
      <h2>评论管理</h2>
    </div>
    
    <el-table :data="comments" border style="width: 100%; margin-top: 20px;">
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="articleId" label="文章ID" width="100" />
      <el-table-column prop="userId" label="用户ID" width="100" />
      <el-table-column prop="content" label="内容" min-width="260" show-overflow-tooltip />
      <el-table-column prop="parentId" label="父评论ID" width="120">
        <template #default="scope">
          {{ scope.row.parentId === 0 ? '顶级评论' : scope.row.parentId }}
        </template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="100">
        <template #default="scope">
          <span :class="scope.row.status === 1 ? 'status-active' : 'status-disabled'">
            {{ scope.row.status === 1 ? '正常' : '禁用' }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="创建时间" width="170" :formatter="fmtTime" />
      <el-table-column label="操作" width="120">
        <template #default="scope">
          <button @click="deleteComment(scope.row.id)" class="action-btn delete-btn">删除</button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getCommentsByArticleId, deleteComment as apiDeleteComment } from '../../api/comment'
import { formatDateTime } from '../../utils'
const fmtTime = (_row, _col, value) => formatDateTime(value)

const comments = ref([])

onMounted(() => {
  loadComments()
})

const loadComments = async () => {
  try {
    const articles = await fetch('/api/article').then(res => res.json())
    if (articles.success) {
      const allComments = []
      for (const article of articles.data) {
        const res = await getCommentsByArticleId(article.id)
        if (res.success) {
          allComments.push(...res.data)
        }
      }
      comments.value = allComments
    }
  } catch (err) {
    console.error('加载评论失败:', err)
  }
}

const deleteComment = async (id) => {
  if (!confirm('确定要删除这条评论吗？')) return
  
  try {
    const res = await apiDeleteComment(id)
    if (res.success) {
      loadComments()
    } else {
      alert(res.message)
    }
  } catch (err) {
    console.error('删除失败:', err)
  }
}
</script>

<style scoped>
.admin-comments {
  background: var(--md-surface-container-low);
  padding: 20px;
  border-radius: 10px;
}

.header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.status-active {
  color: var(--md-success);
  font-weight: bold;
}

.status-disabled {
  color: #d92d20;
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

.delete-btn {
  background: #d92d20;
  color: white;
}

/* v3.0.0 后台统一 */
button { border-radius: 999px !important; font-family: inherit; }
input, select, textarea { border-radius: 12px !important; background: var(--v3-card); color: var(--v3-ink); }

</style>