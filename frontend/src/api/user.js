import request from './request'

export const login = (data) => {
  return request.post('/user/login', data)
}

export const getUserById = (id) => {
  return request.get(`/user/${id}`)
}

export const register = (data) => {
  return request.post('/user/register', data)
}

export const uploadAvatar = (file) => {
  const formData = new FormData()
  formData.append('file', file)
  return request.post('/file/upload/avatar', formData, {
    headers: {
      'Content-Type': 'multipart/form-data'
    }
  })
}

export const updateUser = (id, data) => {
  return request.put(`/user/${id}`, data)
}

export const followUser = (followId) => {
  return request.post(`/follow/${followId}`)
}

export const unfollowUser = (followId) => {
  return request.delete(`/follow/${followId}`)
}

export const isFollowing = (followId) => {
  return request.get(`/follow/status/${followId}`)
}

export const getFollowStats = (userId) => {
  return request.get(`/follow/stats/${userId}`)
}

export const getFollowings = (userId) => {
  return request.get(`/follow/following/${userId}`)
}

export const getFollowers = (userId) => {
  return request.get(`/follow/followers/${userId}`)
}