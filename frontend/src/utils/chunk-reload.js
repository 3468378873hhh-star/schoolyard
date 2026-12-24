// 路由 chunk 加载失败自愈：
// 频繁部署后，移动端浏览器可能缓存着旧 index.html，里面引用的
// /assets/<页面>-<旧hash>.js 已被新部署删除；首次点击懒加载路由时
// 动态 import 404 并静默失败（表现为「点了没反应，刷新后才能进」）。
// 处理办法：识别这类错误后对目标路径做一次硬刷新，拿到新 index.html
// 与新 chunk；用 sessionStorage 按目标路径标记，同一路径只自动刷新
// 一次，避免服务端真故障时死循环；导航成功后清除标记。

const MARK_PREFIX = 'campus-blog:chunk-reload:'

// 正在硬刷新中（本次页面生命周期内），避免 preloadError 与 router.onError 重复触发
let reloading = false

const CHUNK_ERROR_PATTERNS = [
  /ChunkLoadError/i,
  /Loading chunk [\w-]+ failed/i,
  /Failed to fetch dynamically imported module/i,
  /error loading dynamically imported module/i,
  /Importing a module script failed/i,
  /Unable to preload CSS/i
]

export function isChunkLoadError(error) {
  if (!error) return false
  const text = `${error.name || ''} ${error.message || error}`
  return CHUNK_ERROR_PATTERNS.some((re) => re.test(text))
}

function normalizeTarget(targetPath) {
  if (typeof targetPath === 'string' && targetPath.startsWith('/')) return targetPath
  return window.location.pathname + window.location.search + window.location.hash
}

/**
 * 对目标路径硬刷新一次；同一目标路径已自动刷新过则返回 false 不再刷。
 * @returns {boolean} 是否已发起刷新
 */
export function reloadOnceForChunkError(targetPath) {
  if (reloading) return false
  const target = normalizeTarget(targetPath)
  try {
    const key = MARK_PREFIX + target
    if (window.sessionStorage.getItem(key)) return false
    window.sessionStorage.setItem(key, String(Date.now()))
  } catch {
    // sessionStorage 不可用时无法防死循环，宁可不自动刷新
    return false
  }
  reloading = true
  window.location.assign(target)
  return true
}

/** 若是 chunk 加载失败则对目标路径硬刷新一次；返回是否已处理 */
export function handleChunkLoadError(error, targetPath) {
  if (!isChunkLoadError(error)) return false
  return reloadOnceForChunkError(targetPath)
}

/**
 * vite:preloadError 场景：事件触发时还不知道用户想去的目标路由，
 * 且紧接着 router.onError 通常会带着目标路径处理。延迟一小会儿再
 * 兜底刷新当前页；若 onError 已发起刷新（reloading=true）则跳过。
 */
export function scheduleChunkReloadFallback() {
  if (reloading) return
  window.setTimeout(() => {
    if (!reloading) reloadOnceForChunkError()
  }, 350)
}

/** 导航成功后清除该路径的自愈标记，下次部署后仍可再次自愈 */
export function clearChunkReloadMark(targetPath) {
  try {
    window.sessionStorage.removeItem(MARK_PREFIX + normalizeTarget(targetPath))
  } catch {
    // 忽略：标记残留最多让该路径少自愈一次
  }
}
