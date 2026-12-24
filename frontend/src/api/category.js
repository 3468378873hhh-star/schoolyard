import request from './request'

export const getCategories = () => {
  return request.get('/category')
}

export const getCategoryById = (id) => {
  return request.get(`/category/${id}`)
}

export const createCategory = (data) => {
  return request.post('/category', data)
}

export const updateCategory = (id, data) => {
  return request.put(`/category/${id}`, data)
}

export const deleteCategory = (id) => {
  return request.delete(`/category/${id}`)
}