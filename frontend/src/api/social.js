import request from './request'

// v2.0 社交与内容接口封装：视频 / 动态 / 通知 / 收藏 / 关注 / 搜索 / 智能 / 频道
// request 拦截器已返回 response.data，即 { success, data, ... }

// ---------- 视频 ----------
export const getVideoList = (params = {}) => request.get('/video/list', { params })

export const getVideoById = (id, userId) =>
  request.get(`/video/${id}`, { params: userId ? { userId } : {} })

export const getRelatedVideos = (id, limit = 6) =>
  request.get(`/video/${id}/related`, { params: { limit } })

export const publishVideo = (data) => request.post('/video', data)

export const likeVideo = (id, userId) => request.post(`/video/${id}/like`, { userId })

export const favoriteVideo = (id, userId) => request.post(`/video/${id}/favorite`, { userId })

export const shareVideo = (id) => request.post(`/video/${id}/share`)

export const getVideoComments = (id) => request.get(`/video/${id}/comments`)

export const createVideoComment = (id, data) => request.post(`/video/${id}/comments`, data)

export const getAuthorVideos = (authorId) => request.get(`/video/author/${authorId}`)

// ---------- 动态流 ----------
export const getFeed = (params = {}) => request.get('/feed', { params })

// ---------- 通知 ----------
export const getNotifications = (params = {}) => request.get('/notification', { params })

export const getUnreadCount = (userId) =>
  request.get('/notification/unread-count', { params: { userId } })

export const markNotificationsRead = (data) => request.post('/notification/read', data)

// ---------- 文章点赞 / 收藏 ----------
export const toggleArticleLike = (id, userId) => request.post(`/article/${id}/like`, { userId })

export const toggleArticleFavorite = (id, userId) =>
  request.post(`/article/${id}/favorite`, { userId })

export const getArticleState = (id, userId) =>
  request.get(`/article/${id}/state`, { params: { userId } })

export const getFavoriteArticles = (userId) => request.get(`/user/${userId}/favorites`)

export const getFavoriteVideos = (userId) => request.get(`/user/${userId}/favorite-videos`)

// ---------- 关注 ----------
export const followUser = (followId, userId) =>
  request.post(`/follow/${followId}`, null, { params: { userId } })

export const unfollowUser = (followId, userId) =>
  request.delete(`/follow/${followId}`, { params: { userId } })

export const getFollowStatus = (followId, userId) =>
  request.get(`/follow/status/${followId}`, { params: { userId } })

// ---------- 搜索 ----------
export const searchAll = (params = {}) => request.get('/search', { params })

export const searchSuggest = (q) => request.get('/search/suggest', { params: { q } })

export const getHotSearches = () => request.get('/search/hot')

// ---------- 智能（本地算法） ----------
export const getArticleSummary = (id) => request.get(`/smart/article/${id}/summary`)

export const getArticleSentiment = (id) => request.get(`/smart/article/${id}/sentiment`)

export const getRecommendations = (params = {}) => request.get('/smart/recommend', { params })

export const getTagCloud = () => request.get('/tag/cloud')

// ---------- 频道 ----------
export const getChannel = (userId, viewerId) =>
  request.get(`/channel/${userId}`, { params: viewerId ? { viewerId } : {} })
