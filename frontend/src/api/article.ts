import request from './request'
import type { Id, Payload, QueryParams } from './types'

export const getArticles = (params: QueryParams = {}) => {
  // params: { categoryId?, page?, size? }，后端返回 data/total/page/size/pages
  return request.get('/article', { params })
}

export const getHotArticles = (limit = 5) => {
  return request.get('/article/hot', { params: { limit } })
}

export const likeArticle = (id: Id) => {
  return request.post(`/article/${id}/like`)
}

export const getArticleById = (id: Id, userId?: Id) => {
  return request.get(`/article/${id}`, { params: userId ? { userId } : {} })
}

export const createArticle = (data: Payload) => {
  return request.post('/article', data)
}

export const updateArticle = (id: Id, data: Payload) => {
  return request.put(`/article/${id}`, data)
}

export const deleteArticle = (id: Id) => {
  return request.delete(`/article/${id}`)
}

export const searchArticles = (keyword: string) => {
  return request.get('/article/search', { params: { keyword } })
}

export const uploadImage = (
  file: File,
  onUploadProgress?: (percent: number) => void
) => {
  const formData = new FormData()
  formData.append('file', file)
  return request.post('/file/upload/image', formData, {
    headers: {
      'Content-Type': 'multipart/form-data'
    },
    onUploadProgress: (event) => {
      if (onUploadProgress && event.total) {
        onUploadProgress(Math.min(100, Math.round((event.loaded / event.total) * 100)))
      }
    }
  })
}
