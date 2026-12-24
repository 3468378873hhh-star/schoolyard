// 接口层共享类型（v2.2.0 TypeScript 迁移）

/** 后端统一响应体：request 拦截器已返回 response.data，即此结构 */
export interface ApiResponse<T = unknown> {
  success: boolean
  data: T
  message?: string
  // 分页接口附加字段
  total?: number
  page?: number
  size?: number
  pages?: number
  [key: string]: unknown
}

/** 实体 id：后端为数字，路由参数传入时可能是字符串 */
export type Id = number | string

/** 通用查询参数 */
export type QueryParams = Record<string, string | number | boolean | undefined | null>

/** 通用请求体（具体字段由各页面组装，保留索引签名避免误报） */
export type Payload = Record<string, unknown>
