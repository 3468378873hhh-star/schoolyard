import request from './request'

export const getArticles = (params = {}) => {
  // params: { categoryId?, page?, size? }，后端返回 data/total/page/size/pages
  return request.get('/article', { params })
}

export const getHotArticles = (limit = 5) => {
  return request.get('/article/hot', { params: { limit } })
}

export const likeArticle = (id) => {
  return request.post(`/article/${id}/like`)
}

export const getArticleById = (id, userId) => {
  return request.get(`/article/${id}`, { params: userId ? { userId } : {} })
}

export const createArticle = (data) => {
  return request.post('/article', data)
}

export const updateArticle = (id, data) => {
  return request.put(`/article/${id}`, data)
}

export const deleteArticle = (id) => {
  return request.delete(`/article/${id}`)
}

export const searchArticles = (keyword) => {
  return request.get('/article/search', { params: { keyword } })
}

export const uploadImage = (file) => {
  const formData = new FormData()
  formData.append('file', file)
  return request.post('/file/upload/image', formData, {
    headers: {
      'Content-Type': 'multipart/form-data'
    }
  })
}