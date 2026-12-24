import request from './request'
import type { Id, Payload } from './types'

export const login = (data: Payload) => {
  return request.post('/user/login', data)
}

export const getUserById = (id: Id) => {
  return request.get(`/user/${id}`)
}

export const register = (data: Payload) => {
  return request.post('/user/register', data)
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
