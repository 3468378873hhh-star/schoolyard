import axios, { type AxiosRequestConfig } from 'axios'
// ElMessage/ElMessageBox 由 unplugin-auto-import + ElementPlusResolver 按需注入（v2.6.0）
import type { ApiResponse } from './types'

const instance = axios.create({
  baseURL: '/api',
  timeout: 30000,
  // 登录态是 HttpOnly Cookie（同源 /api 代理下发，SameSite=Lax）：
  // 显式声明携带凭据，避免将来 baseURL 变化时浏览器默认不带 Cookie 导致
  // 「登录成功却处处提示请先登录」。
  withCredentials: true
})

/**
 * 请求失败统一 toast（v2.5.0）：
 * - 拦截器延迟 400ms 弹错误提示；若页面 catch 里已自行 ElMessage.error，
 *   则取消拦截器的提示，避免重复 toast（页面文案优先）。
 * - 相同文案 2.5s 内只弹一次（并发多个失败请求不刷屏）。
 * - 后台轮询/旁路请求（未读数、搜索联想、智能摘要/情感、点赞状态、关注状态）
 *   失败静默，不打扰用户；也可通过 config.skipErrorToast 单独关闭。
 */
let lastErrorToastAt = 0
let lastErrorToastText = ''

const originalError = ElMessage.error.bind(ElMessage)
ElMessage.error = ((options: unknown) => {
  const text =
    typeof options === 'string'
      ? options
      : String((options as { message?: unknown })?.message ?? '')
  const now = Date.now()
  if (text && text === lastErrorToastText && now - lastErrorToastAt < 2500) {
    return undefined as never
  }
  lastErrorToastAt = now
  lastErrorToastText = text
  return originalError(options as never)
}) as typeof ElMessage.error

const SILENT_URL = [
  '/notification/unread-count',
  '/search/suggest',
  '/smart/',
  '/state',
  '/follow/status'
]

function scheduleErrorToast(message: string) {
  const scheduledAt = Date.now()
  window.setTimeout(() => {
    // 页面已自行提示（catch 中 ElMessage.error）则不再重复弹
    if (lastErrorToastAt >= scheduledAt) return
    ElMessage.error(message)
  }, 400)
}

instance.interceptors.response.use(
  (response) => {
    return response.data
  },
  (error) => {
    console.error('请求失败:', error)
    const config = (error?.config ?? {}) as AxiosRequestConfig & {
      skipErrorToast?: boolean
    }
    const url = String(config.url ?? '')
    const silent = config.skipErrorToast || SILENT_URL.some((p) => url.includes(p))
    if (!silent) {
      const status = error?.response?.status as number | undefined
      const serverMessage = error?.response?.data?.message as string | undefined
      let message = serverMessage
      if (!message) {
        // 超时多半是免费档后端冷启动唤醒（可达 1–2 分钟），与断网区分提示
        if (error?.code === 'ECONNABORTED') message = '服务器响应超时（可能正在唤醒），请稍后重试'
        else if (!error?.response) message = '网络连接失败，请检查网络后重试'
        else if (status === 404) message = '请求的接口不存在'
        else if (status === 401 || status === 403) message = '登录状态已失效，请重新登录'
        else if (status != null && status >= 500) message = '服务器开小差了，请稍后再试'
        else message = '请求失败，请稍后再试'
      }
      scheduleErrorToast(message)
    }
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
