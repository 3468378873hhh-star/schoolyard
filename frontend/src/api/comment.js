import request from './request'

export const getCommentsByArticleId = (articleId) => {
  return request.get(`/comment/article/${articleId}`)
}

export const createComment = (data) => {
  return request.post('/comment', data)
}

export const deleteComment = (id) => {
  return request.delete(`/comment/${id}`)
}