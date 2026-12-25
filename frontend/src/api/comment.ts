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

export const getCommentsSorted = (articleId: Id, sort: 'latest' | 'hot') => {
  return request.get(`/comment/article/${articleId}`, { params: { sort } })
}

export const toggleCommentLike = (id: Id) => {
  return request.post(`/comment/${id}/like`)
}

export const pinComment = (id: Id, pinned: boolean) => {
  return request.post(`/comment/${id}/pin`, { pinned })
}
