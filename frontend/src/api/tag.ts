import request from './request'
import type { Id, Payload } from './types'

export const getAllTags = () => {
  return request.get('/tag')
}

export const createTag = (data: Payload) => {
  return request.post('/tag', data)
}

export const deleteTag = (id: Id) => {
  return request.delete(`/tag/${id}`)
}

export const bindTags = (articleId: Id, tagIds: Id[]) => {
  return request.post(`/tag/bind/${articleId}`, tagIds)
}

export const getTagsByArticleId = (articleId: Id) => {
  return request.get(`/tag/article/${articleId}`)
}
