// 深浅双模（v3.0.0）：localStorage 记住偏好，html.dark + data-theme 双标记
// （Element Plus 暗色变量认 .dark，新主题令牌认两者）。首屏防闪烁由
// index.html 内联脚本在 CSS 前写入标记，这里负责运行时切换与同步。
import { ref } from 'vue'

const KEY = 'campus-blog-theme'

function initialDark() {
  try {
    const saved = localStorage.getItem(KEY)
    if (saved === 'dark' || saved === 'light') return saved === 'dark'
  } catch { /* 隐私模式忽略 */ }
  return window.matchMedia?.('(prefers-color-scheme: dark)').matches ?? false
}

export const darkMode = ref(typeof window !== 'undefined' ? initialDark() : false)

let darkCssLoaded = false
export function applyTheme() {
  const root = document.documentElement
  root.classList.toggle('dark', darkMode.value)
  root.dataset.theme = darkMode.value ? 'dark' : 'light'
  const meta = document.querySelector('meta[name="theme-color"]')
  if (meta) meta.setAttribute('content', darkMode.value ? '#0e0e10' : '#f4f4f0')
  if (darkMode.value && !darkCssLoaded) {
    darkCssLoaded = true
    import('../styles/dark-overrides.css')
  }
}

export function toggleDarkMode() {
  darkMode.value = !darkMode.value
  try {
    localStorage.setItem(KEY, darkMode.value ? 'dark' : 'light')
  } catch { /* 忽略 */ }
  applyTheme()
}
