<template>
  <div class="user-profile">
    <div class="profile-header">
      <div class="avatar-section">
        <div class="avatar-wrapper">
          <img 
            v-if="user.avatar" 
            :src="'http://localhost:8080' + user.avatar" 
            :alt="user.nickname" 
            class="avatar"
            loading="lazy"
            decoding="async"
          />
          <img 
            v-else 
            src="https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=default%20user%20avatar%20portrait&image_size=square" 
            :alt="user.nickname" 
            class="avatar"
            loading="lazy"
            decoding="async"
          />
          <input 
            v-if="isOwnProfile" 
            type="file" 
            id="avatar-upload" 
            class="avatar-upload"
            accept="image/*"
            @change="handleAvatarUpload"
          />
          <label v-if="isOwnProfile" for="avatar-upload" class="upload-label">
            <span class="upload-icon">+</span>
          </label>
        </div>
        <h2 class="username">{{ user.nickname || user.username }}</h2>
        <p class="user-id">@{{ user.username }}</p>
      </div>
      
      <div class="stats-section">
        <div class="stat-item">
          <span class="stat-value">{{ articleCount }}</span>
          <span class="stat-label">文章</span>
        </div>
        <div class="stat-item cursor-pointer" @click="showFollowings = true">
          <span class="stat-value">{{ followStats.followings || 0 }}</span>
          <span class="stat-label">关注</span>
        </div>
        <div class="stat-item cursor-pointer" @click="showFollowers = true">
          <span class="stat-value">{{ followStats.followers || 0 }}</span>
          <span class="stat-label">粉丝</span>
        </div>
      </div>

      <div class="action-section">
        <button 
          v-if="isOwnProfile" 
          class="action-btn edit-btn"
          @click="showEditModal = true"
        >
          编辑资料
        </button>
        <button 
          v-else-if="isFollowingStatus" 
          class="action-btn follow-btn following"
          @click="handleUnfollow"
        >
          已关注
        </button>
        <button 
          v-else 
          class="action-btn follow-btn"
          @click="handleFollow"
        >
          关注
        </button>
      </div>
    </div>

    <div class="profile-content">
      <div class="tabs">
        <button 
          :class="activeTab === 'articles' ? 'tab active' : 'tab'"
          @click="activeTab = 'articles'"
        >
          我的文章
        </button>
        <button 
          :class="activeTab === 'favorites' ? 'tab active' : 'tab'"
          @click="activeTab = 'favorites'"
        >
          收藏
        </button>
      </div>

      <div v-if="activeTab === 'articles'" class="articles-list">
        <div 
          v-for="article in userArticles" 
          :key="article.id" 
          class="article-card"
          @click="goToArticle(article.id)"
        >
          <h3 class="article-title">{{ article.title }}</h3>
          <p class="article-summary">{{ article.summary }}</p>
          <div class="article-meta">
            <span class="view-count">👁️ {{ article.viewCount }}</span>
            <span class="comment-count">💬 {{ article.commentCount }}</span>
            <span class="post-time">{{ formatDate(article.createdAt) }}</span>
          </div>
        </div>
        <div v-if="userArticles.length === 0" class="empty-state">
          <p>暂无文章</p>
        </div>
      </div>

      <div v-if="activeTab === 'favorites'" class="articles-list">
        <div class="empty-state">
          <p>暂无收藏</p>
        </div>
      </div>
    </div>

    <el-dialog title="编辑资料" v-model="showEditModal" width="400px">
      <form @submit.prevent="saveProfile" class="profile-form">
        <div class="form-item">
          <label>昵称</label>
          <input v-model="editForm.nickname" type="text" placeholder="请输入昵称" class="form-input" />
        </div>
        <div class="form-item">
          <label>邮箱</label>
          <input v-model="editForm.email" type="email" placeholder="请输入邮箱" class="form-input" />
        </div>
        <div class="form-actions">
          <button type="button" @click="showEditModal = false" class="cancel-btn">取消</button>
          <button type="submit" class="submit-btn">保存</button>
        </div>
      </form>
    </el-dialog>

    <el-dialog title="关注列表" v-model="showFollowings" width="600px">
      <div class="follow-list">
        <div 
          v-for="follow in followingList" 
          :key="follow.id" 
          class="follow-item"
          @click="goToProfile(follow.followId)"
        >
          <img 
            :src="getAvatar(follow.followId)" 
            :alt="getUserNickname(follow.followId)" 
            class="follow-avatar"
            loading="lazy"
            decoding="async"
          />
          <div class="follow-info">
            <span class="follow-name">{{ getUserNickname(follow.followId) }}</span>
            <span class="follow-username">@{{ getUsername(follow.followId) }}</span>
          </div>
        </div>
        <div v-if="followingList.length === 0" class="empty-state">
          <p>暂无关注</p>
        </div>
      </div>
    </el-dialog>

    <el-dialog title="粉丝列表" v-model="showFollowers" width="600px">
      <div class="follow-list">
        <div 
          v-for="follower in followerList" 
          :key="follower.id" 
          class="follow-item"
          @click="goToProfile(follower.userId)"
        >
          <img 
            :src="getAvatar(follower.userId)" 
            :alt="getUserNickname(follower.userId)" 
            class="follow-avatar"
            loading="lazy"
            decoding="async"
          />
          <div class="follow-info">
            <span class="follow-name">{{ getUserNickname(follower.userId) }}</span>
            <span class="follow-username">@{{ getUsername(follower.userId) }}</span>
          </div>
        </div>
        <div v-if="followerList.length === 0" class="empty-state">
          <p>暂无粉丝</p>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getUserById, uploadAvatar, updateUser, followUser, unfollowUser, isFollowing, getFollowStats, getFollowings, getFollowers } from '../api/user'
import { getArticles } from '../api/article'

const route = useRoute()
const router = useRouter()

const user = ref({})
const userArticles = ref([])
const followStats = ref({ followings: 0, followers: 0 })
const isFollowingStatus = ref(false)
const activeTab = ref('articles')
const showEditModal = ref(false)
const showFollowings = ref(false)
const showFollowers = ref(false)
const followingList = ref([])
const followerList = ref([])
const otherUsers = ref([])

const editForm = ref({
  nickname: '',
  email: ''
})

const isOwnProfile = computed(() => {
  const currentUser = JSON.parse(localStorage.getItem('user') || '{}')
  return currentUser.id === user.value.id
})

const articleCount = computed(() => userArticles.value.length)

const userId = computed(() => route.params.id)

onMounted(() => {
  loadUser()
  loadArticles()
  loadFollowStats()
  checkFollowingStatus()
})

watch(userId, () => {
  loadUser()
  loadArticles()
  loadFollowStats()
  checkFollowingStatus()
})

const loadUser = async () => {
  try {
    const res = await getUserById(userId.value)
    if (res.success) {
      user.value = res.data
      editForm.value = {
        nickname: user.value.nickname || '',
        email: user.value.email || ''
      }
    }
  } catch (err) {
    console.error('加载用户信息失败:', err)
  }
}

const loadArticles = async () => {
  try {
    const res = await getArticles({ page: 1, size: 100 })
    if (res.success) {
      userArticles.value = res.data.filter(article => article.userId === parseInt(userId.value))
    }
  } catch (err) {
    console.error('加载文章失败:', err)
  }
}

const loadFollowStats = async () => {
  try {
    const res = await getFollowStats(userId.value)
    if (res.success) {
      followStats.value = res.data
    }
  } catch (err) {
    console.error('加载关注统计失败:', err)
  }
}

const checkFollowingStatus = async () => {
  if (isOwnProfile.value) return
  try {
    const res = await isFollowing(userId.value)
    if (res.success) {
      isFollowingStatus.value = res.data
    }
  } catch (err) {
    console.error('检查关注状态失败:', err)
  }
}

const handleAvatarUpload = async (event) => {
  const file = event.target.files[0]
  if (!file) return
  
  try {
    const res = await uploadAvatar(file)
    if (res.success) {
      user.value.avatar = res.data
      await updateUser(user.value.id, { avatar: res.data })
      localStorage.setItem('user', JSON.stringify(user.value))
      alert('头像上传成功')
    } else {
      alert(res.message)
    }
  } catch (err) {
    console.error('上传头像失败:', err)
    alert('上传失败')
  }
}

const handleFollow = async () => {
  try {
    const res = await followUser(userId.value)
    if (res.success) {
      isFollowingStatus.value = true
      followStats.value.followers = (followStats.value.followers || 0) + 1
    } else {
      alert(res.message)
    }
  } catch (err) {
    console.error('关注失败:', err)
  }
}

const handleUnfollow = async () => {
  try {
    const res = await unfollowUser(userId.value)
    if (res.success) {
      isFollowingStatus.value = false
      followStats.value.followers = Math.max(0, (followStats.value.followers || 0) - 1)
    } else {
      alert(res.message)
    }
  } catch (err) {
    console.error('取消关注失败:', err)
  }
}

const saveProfile = async () => {
  try {
    const res = await updateUser(user.value.id, editForm.value)
    if (res.success) {
      user.value.nickname = editForm.value.nickname
      user.value.email = editForm.value.email
      localStorage.setItem('user', JSON.stringify(user.value))
      showEditModal.value = false
      alert('保存成功')
    } else {
      alert(res.message)
    }
  } catch (err) {
    console.error('保存失败:', err)
  }
}

const goToArticle = (id) => {
  router.push(`/article/${id}`)
}

const goToProfile = (id) => {
  showFollowings.value = false
  showFollowers.value = false
  router.push(`/profile/${id}`)
}

const formatDate = (dateStr) => {
  if (!dateStr) return ''
  const date = new Date(dateStr)
  return date.toLocaleDateString('zh-CN')
}

const getAvatar = (id) => {
  const foundUser = otherUsers.value.find(u => u.id === id)
  return foundUser?.avatar 
    ? `http://localhost:8080${foundUser.avatar}`
    : 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=default%20user%20avatar%20portrait&image_size=square'
}

const getUserNickname = (id) => {
  const foundUser = otherUsers.value.find(u => u.id === id)
  return foundUser?.nickname || foundUser?.username || '未知用户'
}

const getUsername = (id) => {
  const foundUser = otherUsers.value.find(u => u.id === id)
  return foundUser?.username || 'unknown'
}
</script>

<style scoped>
.user-profile {
  max-width: 800px;
  margin: 0 auto;
  padding: 20px;
}

.profile-header {
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  border-radius: 15px;
  padding: 40px;
  color: white;
  text-align: center;
  margin-bottom: 20px;
}

.avatar-section {
  margin-bottom: 20px;
}

.avatar-wrapper {
  position: relative;
  display: inline-block;
}

.avatar {
  width: 150px;
  height: 150px;
  border-radius: 50%;
  object-fit: cover;
  border: 4px solid white;
  box-shadow: 0 4px 20px rgba(0,0,0,0.2);
}

.avatar-upload {
  display: none;
}

.upload-label {
  position: absolute;
  bottom: 5px;
  right: 5px;
  width: 35px;
  height: 35px;
  background: #667eea;
  border-radius: 50%;
  border: 3px solid white;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: background 0.3s;
}

.upload-label:hover {
  background: #5568d3;
}

.upload-icon {
  font-size: 20px;
  font-weight: bold;
}

.username {
  margin: 15px 0 5px;
  font-size: 24px;
}

.user-id {
  color: rgba(255,255,255,0.8);
  font-size: 14px;
}

.stats-section {
  display: flex;
  justify-content: center;
  gap: 60px;
  margin: 25px 0;
}

.stat-item {
  text-align: center;
}

.stat-value {
  display: block;
  font-size: 24px;
  font-weight: bold;
}

.stat-label {
  font-size: 14px;
  color: rgba(255,255,255,0.8);
}

.cursor-pointer {
  cursor: pointer;
}

.action-section {
  margin-top: 20px;
}

.action-btn {
  padding: 10px 30px;
  border: none;
  border-radius: 25px;
  font-size: 16px;
  cursor: pointer;
  transition: all 0.3s;
}

.edit-btn {
  background: white;
  color: #667eea;
}

.edit-btn:hover {
  background: rgba(255,255,255,0.9);
}

.follow-btn {
  background: transparent;
  color: white;
  border: 2px solid white;
}

.follow-btn:hover {
  background: white;
  color: #667eea;
}

.follow-btn.following {
  background: rgba(255,255,255,0.2);
}

.follow-btn.following:hover {
  background: rgba(255,255,255,0.3);
  color: white;
}

.profile-content {
  background: white;
  border-radius: 15px;
  padding: 20px;
}

.tabs {
  display: flex;
  border-bottom: 1px solid #eee;
  margin-bottom: 20px;
}

.tab {
  padding: 15px 30px;
  border: none;
  background: none;
  font-size: 16px;
  cursor: pointer;
  color: #999;
  position: relative;
}

.tab.active {
  color: #667eea;
  font-weight: bold;
}

.tab.active::after {
  content: '';
  position: absolute;
  bottom: -1px;
  left: 0;
  right: 0;
  height: 2px;
  background: #667eea;
}

.articles-list {
  display: grid;
  gap: 20px;
}

.article-card {
  padding: 20px;
  border: 1px solid #eee;
  border-radius: 10px;
  cursor: pointer;
  transition: box-shadow 0.3s;
}

.article-card:hover {
  box-shadow: 0 2px 15px rgba(0,0,0,0.1);
}

.article-title {
  margin: 0 0 10px;
  font-size: 18px;
  color: #333;
}

.article-summary {
  margin: 0 0 15px;
  color: #666;
  font-size: 14px;
  line-height: 1.5;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.article-meta {
  display: flex;
  gap: 20px;
  font-size: 13px;
  color: #999;
}

.empty-state {
  text-align: center;
  padding: 50px;
  color: #999;
}

.profile-form {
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
  color: #666;
}

.form-input {
  padding: 10px 15px;
  border: 1px solid #ddd;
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
  border: 1px solid #ddd;
  border-radius: 8px;
  cursor: pointer;
}

.submit-btn {
  background: #667eea;
  color: white;
  padding: 10px 20px;
  border: none;
  border-radius: 8px;
  cursor: pointer;
}

.follow-list {
  max-height: 400px;
  overflow-y: auto;
}

.follow-item {
  display: flex;
  align-items: center;
  padding: 15px;
  border-bottom: 1px solid #eee;
  cursor: pointer;
  transition: background 0.2s;
}

.follow-item:hover {
  background: #f9f9f9;
}

.follow-avatar {
  width: 50px;
  height: 50px;
  border-radius: 50%;
  object-fit: cover;
  margin-right: 15px;
}

.follow-info {
  display: flex;
  flex-direction: column;
}

.follow-name {
  font-weight: bold;
  color: #333;
}

.follow-username {
  font-size: 13px;
  color: #999;
}
</style>