// 通用工具：当前用户、时间/数字格式化、封面渐变、关键词高亮、评论树等

/** localStorage 中保存的登录用户（字段以后端返回为准） */
export interface CurrentUser {
  id: number | string
  [key: string]: unknown
}

/** 读取 localStorage 中的登录用户，未登录返回 null */
export function getCurrentUser(): CurrentUser | null {
  try {
    const raw = localStorage.getItem('user')
    if (!raw) return null
    const user = JSON.parse(raw) as CurrentUser | null
    return user && user.id != null ? user : null
  } catch {
    return null
  }
}

export function getCurrentUserId(): number | string | undefined {
  const user = getCurrentUser()
  return user ? user.id : undefined
}

/** 相对时间：刚刚 / x分钟前 / x小时前 / x天前 / 日期 */
export function formatTime(dateStr?: string | number | Date | null): string {
  if (!dateStr) return ''
  const date = new Date(String(dateStr).replace(' ', 'T'))
  if (Number.isNaN(date.getTime())) return String(dateStr)
  const diff = Date.now() - date.getTime()
  const minute = 60 * 1000
  const hour = 60 * minute
  const day = 24 * hour
  if (diff < minute) return '刚刚'
  if (diff < hour) return `${Math.floor(diff / minute)}分钟前`
  if (diff < day) return `${Math.floor(diff / hour)}小时前`
  if (diff < 30 * day) return `${Math.floor(diff / day)}天前`
  return date.toLocaleDateString('zh-CN')
}

/** 日期时间：2026/12/24 23:05（后台表格等） */
export function formatDateTime(dateStr?: string | number | Date | null): string {
  if (!dateStr) return '—'
  const date = new Date(String(dateStr).replace(' ', 'T'))
  if (Number.isNaN(date.getTime())) return String(dateStr)
  const pad = (v: number): string => String(v).padStart(2, '0')
  return `${date.getFullYear()}/${pad(date.getMonth() + 1)}/${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

export function formatDate(dateStr?: string | number | Date | null): string {
  if (!dateStr) return ''
  const date = new Date(String(dateStr).replace(' ', 'T'))
  if (Number.isNaN(date.getTime())) return String(dateStr)
  return date.toLocaleDateString('zh-CN')
}

/** 播放/点赞数格式化：1.2万 */
export function formatCount(num?: number | string | null): string {
  const n = Number(num) || 0
  if (n >= 10000) return `${(n / 10000).toFixed(1).replace(/\.0$/, '')}万`
  return String(n)
}

/** 时长：秒数或已格式化字符串均可，输出 mm:ss */
export function formatDuration(duration?: number | string | null): string {
  if (duration == null || duration === '') return ''
  if (typeof duration === 'string' && duration.includes(':')) {
    // 未知时长不显示 0:00（v2.5.0）
    return /^0+:0+$/.test(duration.trim()) ? '' : duration
  }
  const total = Math.round(Number(duration))
  if (Number.isNaN(total) || total <= 0) return ''
  const h = Math.floor(total / 3600)
  const m = Math.floor((total % 3600) / 60)
  const s = total % 60
  const pad = (v: number): string => String(v).padStart(2, '0')
  return h > 0 ? `${h}:${pad(m)}:${pad(s)}` : `${pad(m)}:${pad(s)}`
}

const FALLBACK_GRADIENTS: string[] = [
  'linear-gradient(135deg, #6750a4 0%, #9a82db 100%)',
  'linear-gradient(135deg, #7d5260 0%, #d48ca6 100%)',
  'linear-gradient(135deg, #386a20 0%, #8bc34a 100%)',
  'linear-gradient(135deg, #006874 0%, #4dd0e1 100%)',
  'linear-gradient(135deg, #8f4c00 0%, #ffb74d 100%)',
  'linear-gradient(135deg, #315da8 0%, #82b1ff 100%)'
]

/** 渐变封面样式：优先用后端 coverGradient，缺失时按 id 稳定取一个兜底渐变 */
export function gradientStyle(
  coverGradient?: string | null,
  seed: number | string = 0
): { background: string } {
  const gradient =
    coverGradient && String(coverGradient).includes('gradient')
      ? coverGradient
      : FALLBACK_GRADIENTS[Math.abs(Number(seed) || 0) % FALLBACK_GRADIENTS.length]
  return { background: gradient }
}

export function escapeHtml(text: unknown): string {
  return String(text ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
}

/**
 * 富文本白名单净化（v2.5.0，防存储型 XSS，覆盖存量数据）：
 * 只保留排版标签；属性只保留 a[href,title]、img[src,alt,title]，
 * URL 协议限 http/https/相对路径；危险标签连内容移除，未知标签剥标签留文本。
 * 后端入库时另有 HtmlSanitizer 双层防护。
 */
const SANITIZE_ALLOWED = new Set([
  'p', 'br', 'strong', 'b', 'em', 'i', 'u', 's', 'del', 'ins',
  'ul', 'ol', 'li', 'blockquote', 'code', 'pre',
  'h1', 'h2', 'h3', 'h4', 'h5', 'h6',
  'a', 'img', 'span', 'div', 'hr',
  'table', 'thead', 'tbody', 'tr', 'th', 'td', 'caption'
])
const SANITIZE_DROP = new Set([
  'script', 'style', 'iframe', 'object', 'embed', 'form', 'input',
  'button', 'textarea', 'select', 'option', 'svg', 'math', 'link',
  'meta', 'title', 'head', 'noscript', 'template', 'video', 'audio',
  'source', 'canvas', 'details', 'summary'
])

function isSafeUrl(url: string): boolean {
  const u = url.trim().replace(/[\u0000-\u0020]/g, '')
  if (!u) return false
  const lower = u.toLowerCase()
  if (
    lower.startsWith('http://') || lower.startsWith('https://') ||
    u.startsWith('/') || u.startsWith('#') || u.startsWith('./') || u.startsWith('../')
  ) return true
  return !u.includes(':')
}

export function sanitizeHtml(html?: string | null): string {
  if (!html) return ''
  const doc = new DOMParser().parseFromString(String(html), 'text/html')
  const walk = (node: Node): void => {
    Array.from(node.childNodes).forEach((child) => {
      if (child.nodeType === Node.COMMENT_NODE) {
        child.remove()
        return
      }
      if (child.nodeType !== Node.ELEMENT_NODE) return
      const el = child as Element
      const tag = el.tagName.toLowerCase()
      if (SANITIZE_DROP.has(tag)) {
        el.remove()
        return
      }
      if (!SANITIZE_ALLOWED.has(tag)) {
        // 未知标签：先净化子节点，再以子节点替换自身（剥标签留内容）
        walk(el)
        el.replaceWith(...Array.from(el.childNodes))
        return
      }
      Array.from(el.attributes).forEach((attr) => {
        const name = attr.name.toLowerCase()
        const allowed =
          (tag === 'a' && (name === 'href' || name === 'title')) ||
          (tag === 'img' && (name === 'src' || name === 'alt' || name === 'title'))
        if (!allowed || ((name === 'href' || name === 'src') && !isSafeUrl(attr.value))) {
          el.removeAttribute(attr.name)
        }
      })
      if (tag === 'a' && el.hasAttribute('href')) {
        el.setAttribute('rel', 'noopener noreferrer')
      }
      if (tag === 'img' && el.hasAttribute('src')) {
        el.setAttribute('loading', 'lazy')
        el.setAttribute('decoding', 'async')
      }
      walk(el)
    })
  }
  walk(doc.body)
  return doc.body.innerHTML
}

/** 关键词高亮：先转义原文与关键词，再替换，避免 XSS */
export function highlightKeyword(text: unknown, keyword?: string | null): string {
  const safe = escapeHtml(text)
  const kw = String(keyword || '').trim()
  if (!kw) return safe
  const escapedKw = escapeHtml(kw).replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
  return safe.replace(new RegExp(escapedKw, 'gi'), (m) => `<mark class="kw-mark">${m}</mark>`)
}

export function debounce<T extends (...args: never[]) => void>(
  fn: T,
  wait = 300
): (...args: Parameters<T>) => void {
  let timer: ReturnType<typeof setTimeout> | null = null
  return (...args: Parameters<T>) => {
    if (timer) clearTimeout(timer)
    timer = setTimeout(() => fn(...args), wait)
  }
}

/**
 * 媒体地址解析（v2.7.0）：上传文件存后端 /uploads/*。
 * 线上前端静态站已配 rewrite 把 /uploads/* 反代到后端；为防 rewrite
 * 生效前/失效时破图，前端在 onrender.com 域名下直接拼后端域名
 * （campus-blog-api.onrender.com，与 render.yaml 后端服务名一致）。
 * 本地 dev 走 vite proxy 的 /uploads 相对路径；完整 URL 原样返回。
 */
export function resolveMediaUrl(url?: string | null): string {
  if (!url) return ''
  const v = String(url)
  if (/^(https?:|data:|blob:)/.test(v)) return v
  const path = v.startsWith('/') ? v : `/${v}`
  const host = typeof window !== 'undefined' ? window.location.hostname : ''
  return path.startsWith('/uploads/') &&
    host.endsWith('.onrender.com') &&
    host !== 'campus-blog-api.onrender.com'
    ? `https://campus-blog-api.onrender.com${path}`
    : path
}

/** 头像地址：完整 URL 直接用；/uploads/* 走 resolveMediaUrl */
export function avatarUrl(avatar?: string | null): string {
  return resolveMediaUrl(avatar)
}

/** 由名称生成稳定的头像底色 */
export function nameColor(name?: string | null): string {
  const str = String(name || '校')
  let hash = 0
  for (let i = 0; i < str.length; i++) hash = (hash * 31 + str.charCodeAt(i)) >>> 0
  return FALLBACK_GRADIENTS[hash % FALLBACK_GRADIENTS.length]
}

export type VideoSourceType = '' | 'bilibili' | 'youtube' | 'mp4' | 'unknown'

/** 识别视频链接来源 */
export function detectVideoSource(url?: string | null): { type: VideoSourceType; label: string } {
  const value = String(url || '').trim()
  if (!value) return { type: '', label: '' }
  if (/bilibili\.com|b23\.tv/i.test(value))
    return { type: 'bilibili', label: '已识别：哔哩哔哩（B站）视频' }
  if (/youtube\.com|youtu\.be/i.test(value))
    return { type: 'youtube', label: '已识别：YouTube 视频' }
  if (/\.mp4(\?|#|$)/i.test(value)) return { type: 'mp4', label: '已识别：MP4 直链视频' }
  return { type: 'unknown', label: '无法识别该链接，请粘贴 B站 / YouTube 链接或 MP4 直链' }
}

/** 评论树节点：原评论字段 + children 子回复 */
export interface CommentTreeNode {
  id: number | string
  parentId?: number | string | null
  children: CommentTreeNode[]
  [key: string]: unknown
}

/**
 * 把扁平评论列表组装成树：顶级评论带 children（子回复）。
 * parentId 为 0/null/缺失，或父评论不在列表中时视为顶级。
 */
export function buildCommentTree(
  comments?: Array<Record<string, unknown> & { id: number | string; parentId?: number | string | null }> | null
): CommentTreeNode[] {
  const list = Array.isArray(comments) ? comments : []
  const map = new Map<number | string, CommentTreeNode>()
  list.forEach((c) => map.set(c.id, { ...c, children: [] }))
  const roots: CommentTreeNode[] = []
  map.forEach((node) => {
    const parentId = node.parentId
    if (parentId && parentId !== 0 && map.has(parentId)) {
      map.get(parentId)!.children.push(node)
    } else {
      roots.push(node)
    }
  })
  return roots
}

/** 复制文本到剪贴板，成功返回 true */
export async function copyToClipboard(text: string): Promise<boolean> {
  try {
    if (navigator.clipboard && window.isSecureContext) {
      await navigator.clipboard.writeText(text)
      return true
    }
    const textarea = document.createElement('textarea')
    textarea.value = text
    textarea.style.position = 'fixed'
    textarea.style.opacity = '0'
    document.body.appendChild(textarea)
    textarea.select()
    const ok = document.execCommand('copy')
    document.body.removeChild(textarea)
    return ok
  } catch {
    return false
  }
}
