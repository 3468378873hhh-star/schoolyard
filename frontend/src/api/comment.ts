import request from './request'
import type { Id, Payload } from './types'

export const getCommentsByArticleId = (articleId: Id) => {
  return request.get(`/comment/article/${articleId}`)
}

export const createComment = (data: Payload) => {
  return request.post('/comment', data)
}

export const deleteComment = (id: Id) => {
  return request.delete(`/comment/${id}`)
}
