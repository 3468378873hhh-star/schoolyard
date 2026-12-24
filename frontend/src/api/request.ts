import axios, { type AxiosRequestConfig } from 'axios'
import type { ApiResponse } from './types'

const instance = axios.create({
  baseURL: '/api',
  timeout: 30000
})

instance.interceptors.response.use(
  (response) => {
    return response.data
  },
  (error) => {
    console.error('请求失败:', error)
    return Promise.reject(error)
  }
)

/**
 * 拦截器已把响应解包为后端统一响应体 { success, data, ... }，
 * 因此这里按解包后的真实返回类型对外声明，而不是 AxiosResponse。
 */
export interface RequestClient {
  get<T = unknown>(url: string, config?: AxiosRequestConfig): Promise<ApiResponse<T>>
  post<T = unknown>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<ApiResponse<T>>
  put<T = unknown>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<ApiResponse<T>>
  delete<T = unknown>(url: string, config?: AxiosRequestConfig): Promise<ApiResponse<T>>
}

const request = instance as unknown as RequestClient

export default request
