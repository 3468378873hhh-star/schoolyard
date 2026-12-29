// 还原文章真实照片封面（v3.0.3，Pexels 免费图库）：jpg 二进制无法经 GitHub snapshot 通道推送，
// 以 base64 分片文本存于 scripts/cover-data/，构建前解码写入 public/covers/articles/。
// 与 gen-videos.mjs 同一方式，校验大小与 SHA-256。
import { readFileSync, writeFileSync, mkdirSync, existsSync, statSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { createHash } from 'node:crypto'

const here = dirname(fileURLToPath(import.meta.url))
const dataDir = join(here, 'article-cover-data')
const outDir = join(here, '..', 'public', 'covers', 'articles')
const manifest = JSON.parse(readFileSync(join(dataDir, 'manifest.json'), 'utf8'))
mkdirSync(outDir, { recursive: true })
for (const [name, meta] of Object.entries(manifest)) {
  const out = join(outDir, name)
  if (existsSync(out) && statSync(out).size === meta.size) {
    const sha = createHash('sha256').update(readFileSync(out)).digest('hex')
    if (sha === meta.sha256) continue
  }
  const stem = name.replace(/\.jpg$/, '')
  let b64 = ''
  for (let i = 0; i < meta.chunks; i++) {
    b64 += readFileSync(join(dataDir, `${stem}.b64.${String(i).padStart(2, '0')}`), 'utf8').trim()
  }
  const buf = Buffer.from(b64, 'base64')
  const sha = createHash('sha256').update(buf).digest('hex')
  if (buf.length !== meta.size || sha !== meta.sha256) {
    throw new Error(`cover restore mismatch: ${name} size=${buf.length} sha=${sha}`)
  }
  writeFileSync(out, buf)
  console.log(`restored public/covers/articles/${name} (${buf.length} bytes)`)
}
