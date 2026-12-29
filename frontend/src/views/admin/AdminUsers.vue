<template>
  <div class="admin-users">
    <div class="header">
      <h2>用户管理</h2>
    </div>
    
    <el-table :data="users" border style="width: 100%; margin-top: 20px;">
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="username" label="用户名" min-width="160" show-overflow-tooltip />
      <el-table-column prop="nickname" label="昵称" min-width="160" show-overflow-tooltip />
      <!-- 邮箱为隐私字段，公开接口不再返回（v2.5.0），后台列表亦不展示 -->
      <el-table-column prop="role" label="角色" width="100">
        <template #default="scope">
          <span :class="scope.row.role === 1 ? 'role-admin' : 'role-user'">
            {{ scope.row.role === 1 ? '管理员' : '普通用户' }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="100">
        <template #default="scope">
          <span :class="scope.row.status === 1 ? 'status-active' : 'status-disabled'">
            {{ scope.row.status === 1 ? '启用' : '禁用' }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="创建时间" width="170" :formatter="fmtTime" />
    </el-table>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getUserById } from '../../api/user'
import { formatDateTime } from '../../utils'
const fmtTime = (_row, _col, value) => formatDateTime(value)

const users = ref([])

onMounted(() => {
  loadUsers()
})

const loadUsers = async () => {
  try {
    const res1 = await getUserById(1)
    const res2 = await getUserById(2)
    const loadedUsers = []
    if (res1.success) loadedUsers.push(res1.data)
    if (res2.success) loadedUsers.push(res2.data)
    users.value = loadedUsers
  } catch (err) {
    console.error('加载用户失败:', err)
  }
}
</script>

<style scoped>
.admin-users {
  background: var(--md-surface-container-low);
  padding: 20px;
  border-radius: 10px;
}

.header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.role-admin {
  color: var(--v3-ink);
  font-weight: bold;
}

.role-user {
  color: var(--md-success);
  font-weight: bold;
}

.status-active {
  color: var(--md-success);
  font-weight: bold;
}

.status-disabled {
  color: #d92d20;
  font-weight: bold;
}

/* v3.0.0 后台统一 */
button { border-radius: 999px !important; font-family: inherit; }
input, select, textarea { border-radius: 12px !important; background: var(--v3-card); color: var(--v3-ink); }

</style>