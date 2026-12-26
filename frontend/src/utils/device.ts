// 双端分离（v2.8.0）：PC / 移动两套布局，同域名同后端、共享路由与业务逻辑。
// - auto（默认）：按设备判定——视口 ≤768px，或触屏且屏幕短边 ≤900px 走移动布局
// - mobile / desktop：用户手动切换，localStorage 记住偏好，切换即时生效
// 强制桌面版在小屏上通过 viewport width=1280 让浏览器整体缩放呈现桌面布局；
// 因此设备判定用 screen 尺寸而非视口宽度，避免改 viewport 后判定翻转。
import { reactive, computed } from 'vue'

export type ViewMode = 'auto' | 'mobile' | 'desktop'
export type EffectiveView = 'mobile' | 'desktop'

const STORAGE_KEY = 'campus-blog-view-mode'

function readPref(): ViewMode {
  try {
    const v = localStorage.getItem(STORAGE_KEY)
    return v === 'mobile' || v === 'desktop' ? v : 'auto'
  } catch {
    return 'auto'
  }
}

function detectMobileDevice(): boolean {
  if (typeof window === 'undefined') return false
  const coarse = window.matchMedia?.('(pointer: coarse)').matches
  const shortSide = Math.min(window.screen?.width || 9999, window.screen?.height || 9999)
  const narrowViewport = window.innerWidth <= 768
  return narrowViewport || (coarse && shortSide <= 900)
}

export const deviceState = reactive({
  pref: readPref() as ViewMode,
  isMobileDevice: detectMobileDevice(),
})

export const effectiveView = computed<EffectiveView>(() =>
  deviceState.pref === 'auto' ? (deviceState.isMobileDevice ? 'mobile' : 'desktop') : deviceState.pref
)
export const isMobileView = computed(() => effectiveView.value === 'mobile')

function applyView() {
  const view = effectiveView.value
  const root = document.documentElement
  root.dataset.view = view
  root.dataset.viewPref = deviceState.pref
  root.classList.toggle('view-mobile', view === 'mobile')
  root.classList.toggle('view-desktop', view === 'desktop')
  // viewport：强制桌面且设备为小屏时按 1280 宽缩放；其余恢复 device-width + 安全区
  const meta = document.querySelector('meta[name="viewport"]')
  if (meta) {
    meta.setAttribute(
      'content',
      view === 'desktop' && deviceState.isMobileDevice
        ? 'width=1280'
        : 'width=device-width, initial-scale=1.0, viewport-fit=cover'
    )
  }
}

export function setViewMode(mode: ViewMode) {
  deviceState.pref = mode
  try {
    if (mode === 'auto') localStorage.removeItem(STORAGE_KEY)
    else localStorage.setItem(STORAGE_KEY, mode)
  } catch {
    // 隐私模式下 localStorage 不可用：仅本次生效
  }
  applyView()
}

/** 在移动版 / 桌面版之间一键切换（写入偏好） */
export function toggleViewMode() {
  setViewMode(effectiveView.value === 'mobile' ? 'desktop' : 'mobile')
}

let initialized = false
export function initDeviceView() {
  if (initialized) return
  initialized = true
  applyView()
  const onResize = () => {
    const next = detectMobileDevice()
    if (next !== deviceState.isMobileDevice) {
      deviceState.isMobileDevice = next
      applyView()
    }
  }
  window.addEventListener('resize', onResize, { passive: true })
  window.addEventListener('orientationchange', onResize)
}
