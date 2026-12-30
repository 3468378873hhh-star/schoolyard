import request from './request'
import type { Id, Payload, QueryParams } from './types'

// v2.0 社交与内容接口封装：视频 / 动态 / 通知 / 收藏 / 关注 / 搜索 / 智能 / 频道
// request 拦截器已返回 response.data，即 { success, data, ... }

// ---------- 视频 ----------
// v3.0.2 前端兜底：卡通/外链种子视频一概不显示（后端迁移删行前也不露出）
const CARTOON_VIDEO_PATTERNS = [/big_buck_bunny/i, /elephantsdream/i, /sintel/i, /tears_of_steel/i, /archive\.org/i, /media\.w3\.org/i, /interactive-examples\.mdn/i, /test-videos\.co\.uk/i, /gtv-videos-bucket/i]
export function isCartoonSeedVideo(v: any): boolean {
  const u = String(v?.url || v?.embedUrl || '')
  return CARTOON_VIDEO_PATTERNS.some((re) => re.test(u))
}
function filterVideos(res: any): any {
  const d = res?.data
  if (Array.isArray(d)) res.data = d.filter((v: any) => !isCartoonSeedVideo(v))
  else if (Array.isArray(d?.records)) d.records = d.records.filter((v: any) => !isCartoonSeedVideo(v))
  else if (Array.isArray(d?.list)) d.list = d.list.filter((v: any) => !isCartoonSeedVideo(v))
  return res
}

export const getVideoList = (params: QueryParams = {}) => request.get('/video/list', { params }).then(filterVideos)

export const getVideoById = (id: Id, userId?: Id) =>
  request.get(`/video/${id}`, { params: userId ? { userId } : {} })

export const getRelatedVideos = (id: Id, limit = 6) =>
  request.get(`/video/${id}/related`, { params: { limit } }).then(filterVideos)

export const publishVideo = (data: Payload) => request.post('/video', data)

/** 删除视频（作者/管理员，v3.1.0） */
export const deleteVideo = (id: Id) => request.delete(`/video/${id}`)

// v3.0.7 本地视频上传：拖拽/点击选择，进度回调，不设文件大小上限、上传不设超时
export const uploadVideoFile = (
  file: File,
  onUploadProgress?: (percent: number) => void
) => {
  const formData = new FormData()
  formData.append('file', file)
  return request.post('/file/upload/video', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
    timeout: 0,
    onUploadProgress: (event) => {
      if (onUploadProgress && event.total) {
        onUploadProgress(Math.min(100, Math.round((event.loaded / event.total) * 100)))
      }
    }
  })
}

export const likeVideo = (id: Id, userId: Id) => request.post(`/video/${id}/like`, { userId })

export const favoriteVideo = (id: Id, userId: Id) =>
  request.post(`/video/${id}/favorite`, { userId })

export const shareVideo = (id: Id) => request.post(`/video/${id}/share`)

export const getVideoComments = (id: Id) => request.get(`/video/${id}/comments`)

export const createVideoComment = (id: Id, data: Payload) =>
  request.post(`/video/${id}/comments`, data)

export const getAuthorVideos = (authorId: Id) => request.get(`/video/author/${authorId}`).then(filterVideos)

// ---------- 动态流 ----------
export const getFeed = (params: QueryParams = {}) => request.get('/feed', { params })

// ---------- 通知 ----------
export const getNotifications = (params: QueryParams = {}) =>
  request.get('/notification', { params })

export const getUnreadCount = (userId: Id) =>
  request.get('/notification/unread-count', { params: { userId } })

export const markNotificationsRead = (data: Payload) => request.post('/notification/read', data)

// ---------- 文章点赞 / 收藏 ----------
export const toggleArticleLike = (id: Id, userId: Id) =>
  request.post(`/article/${id}/like`, { userId })

export const toggleArticleFavorite = (id: Id, userId: Id) =>
  request.post(`/article/${id}/favorite`, { userId })

export const getArticleState = (id: Id, userId: Id) =>
  request.get(`/article/${id}/state`, { params: { userId } })

export const getFavoriteArticles = (userId: Id) => request.get(`/user/${userId}/favorites`)

export const getFavoriteVideos = (userId: Id) => request.get(`/user/${userId}/favorite-videos`).then(filterVideos)

// ---------- 关注 ----------
export const followUser = (followId: Id, userId: Id) =>
  request.post(`/follow/${followId}`, null, { params: { userId } })

export const unfollowUser = (followId: Id, userId: Id) =>
  request.delete(`/follow/${followId}`, { params: { userId } })

export const getFollowStatus = (followId: Id, userId: Id) =>
  request.get(`/follow/status/${followId}`, { params: { userId } })

// ---------- 搜索 ----------
export const searchAll = (params: QueryParams = {}) => request.get('/search', { params })

export const searchSuggest = (q: string) => request.get('/search/suggest', { params: { q } })

export const getHotSearches = () => request.get('/search/hot')

// ---------- 智能（本地算法） ----------
export const getArticleSummary = (id: Id) => request.get(`/smart/article/${id}/summary`)
export const getRelatedArticles = (id: Id, limit = 4) =>
  request.get(`/smart/article/${id}/related`, { params: { limit } })

export const getArticleSentiment = (id: Id) => request.get(`/smart/article/${id}/sentiment`)

export const getRecommendations = (params: QueryParams = {}) =>
  request.get('/smart/recommend', { params })

export const getTagCloud = () => request.get('/tag/cloud')

// ---------- 频道 ----------
export const getChannel = (userId: Id, viewerId?: Id) =>
  request.get(`/channel/${userId}`, { params: viewerId ? { viewerId } : {} })
