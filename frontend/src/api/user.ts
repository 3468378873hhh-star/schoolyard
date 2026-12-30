import request from './request'
import type { Id, Payload } from './types'

// 登录/注册单独放宽超时（v2.8.1）：免费档后端闲置后冷启动唤醒可达 1–2 分钟，
// 此前统一 30s 超时会在后端醒来前先报「网络连接失败」，PC/手机都中招。
// 登录/注册往往是用户打开站点后的第一个写请求，最容易撞上冷启动。
const AUTH_TIMEOUT = 120000

export const login = (data: Payload) => {
  return request.post('/user/login', data, { timeout: AUTH_TIMEOUT })
}

/** 退出登录：通知后端清除登录 Cookie（此前只清 localStorage，Cookie 仍有效 7 天） */
export const logout = () => {
  return request.post('/user/logout', undefined, {
    timeout: AUTH_TIMEOUT,
    // 退出失败不打扰用户：本地登录态照常清除
    skipErrorToast: true
  } as never)
}

/**
 * 登录/注册页打开时预热后端（v2.8.1）：打一个免限流的轻量读接口把
 * 休眠中的后端唤醒，用户填表单的这段时间正好完成冷启动，
 * 点提交时不再干等。失败静默，不影响表单使用。
 */
export const warmUpBackend = () => {
  request
    .get('/category', { timeout: AUTH_TIMEOUT, skipErrorToast: true } as never)
    .catch(() => {})
}

export const getUserById = (id: Id) => {
  return request.get(`/user/${id}`)
}

/** 管理员用户列表（v3.1.0：后台用户管理改真实接口，不再硬编码 2 人） */
export const getUsers = () => request.get('/user')

/** 管理员启用/禁用用户（v3.1.0） */
export const setUserStatus = (id: Id, status: number) =>
  request.put(`/user/${id}/status`, { status })

/** 修改密码（本人凭原密码 / 管理员重置，v3.1.0 默认密码改密弹窗用） */
export const resetPassword = (id: Id, data: Payload) =>
  request.post(`/user/reset-password/${id}`, data)

export const register = (data: Payload) => {
  return request.post('/user/register', data, { timeout: AUTH_TIMEOUT })
}

export const uploadAvatar = (file: File) => {
  const formData = new FormData()
  formData.append('file', file)
  return request.post('/file/upload/avatar', formData, {
    headers: {
      'Content-Type': 'multipart/form-data'
    }
  })
}

export const updateUser = (id: Id, data: Payload) => {
  return request.put(`/user/${id}`, data)
}

export const followUser = (followId: Id) => {
  return request.post(`/follow/${followId}`)
}

export const unfollowUser = (followId: Id) => {
  return request.delete(`/follow/${followId}`)
}

export const isFollowing = (followId: Id) => {
  return request.get(`/follow/status/${followId}`)
}

export const getFollowStats = (userId: Id) => {
  return request.get(`/follow/stats/${userId}`)
}

export const getFollowings = (userId: Id) => {
  return request.get(`/follow/following/${userId}`)
}

export const getFollowers = (userId: Id) => {
  return request.get(`/follow/followers/${userId}`)
}
