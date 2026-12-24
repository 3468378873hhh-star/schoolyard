import request from './request'

export const getAllTags = () => {
  return request.get('/tag')
}

export const createTag = (data) => {
  return request.post('/tag', data)
}

export const deleteTag = (id) => {
  return request.delete(`/tag/${id}`)
}

export const bindTags = (articleId, tagIds) => {
  return request.post(`/tag/bind/${articleId}`, tagIds)
}

export const getTagsByArticleId = (articleId) => {
  return request.get(`/tag/article/${articleId}`)
}