import request from './request'

export type PolishStyle = 'elegant' | 'concise' | 'lively' | 'formal'

export interface TextPolishPayload {
  title?: string
  summary?: string
  content?: string
  style: PolishStyle
  variant: number
}

export interface TextPolishResult {
  title: string
  summary: string
  content: string
  style: PolishStyle
  variant: number
  changes: string[]
  suggestions: string[]
  provider?: 'deepseek' | 'local'
}

/**
 * AI 文字优化（v2.9.1）：DeepSeek 大模型处理，无密钥/失败自动降级本地引擎。
 * 冷启动 + 大模型生成可能较慢，超时放宽到 150s；错误由面板自行提示（skipErrorToast）。
 */
export const polishText = (payload: TextPolishPayload) =>
  request.post<TextPolishResult>('/smart/text-polish', payload, {
    timeout: 150000,
    // @ts-expect-error 自定义标记：拦截器据此跳过统一 toast
    skipErrorToast: true
  })
