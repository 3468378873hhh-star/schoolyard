// 还原自托管短视频（v3.0.0）：mp4 二进制无法经 GitHub snapshot 通道推送，
// 以 base64 分片文本存于 scripts/video-data/，构建前解码写入 public/videos/。
// 与 gen-og-cover.mjs 同一既往方式。校验大小与 SHA-256，不一致直接报错中断构建。
import { readFileSync, writeFileSync, mkdirSync, existsSync, statSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { createHash } from 'node:crypto'

const here = dirname(fileURLToPath(import.meta.url))
const dataDir = join(here, 'video-data')
const outDir = join(here, '..', 'public', 'videos')
const manifest = JSON.parse(readFileSync(join(dataDir, 'manifest.json'), 'utf8'))
mkdirSync(outDir, { recursive: true })
for (const [name, meta] of Object.entries(manifest)) {
  const out = join(outDir, name)
  if (existsSync(out) && statSync(out).size === meta.size) {
    const sha = createHash('sha256').update(readFileSync(out)).digest('hex')
    if (sha === meta.sha256) continue
  }
  const stem = name.replace(/\.mp4$/, '')
  let b64 = ''
  for (let i = 0; i < meta.chunks; i++) {
    b64 += readFileSync(join(dataDir, `${stem}.b64.${String(i).padStart(2, '0')}`), 'utf8').trim()
  }
  const buf = Buffer.from(b64, 'base64')
  const sha = createHash('sha256').update(buf).digest('hex')
  if (buf.length !== meta.size || sha !== meta.sha256) {
    throw new Error(`video restore mismatch: ${name} size=${buf.length} sha=${sha}`)
  }
  writeFileSync(out, buf)
  console.log(`restored public/videos/${name} (${buf.length} bytes)`)
}
