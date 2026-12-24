import request from './request'
import type { Id, Payload } from './types'

export const getCategories = () => {
  return request.get('/category')
}

export const getCategoryById = (id: Id) => {
  return request.get(`/category/${id}`)
}

export const createCategory = (data: Payload) => {
  return request.post('/category', data)
}

export const updateCategory = (id: Id, data: Payload) => {
  return request.put(`/category/${id}`, data)
}

export const deleteCategory = (id: Id) => {
  return request.delete(`/category/${id}`)
}
