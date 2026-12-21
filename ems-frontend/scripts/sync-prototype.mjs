// 构建/开发前，把工作区根目录的单文件交互原型同步到 public/，
// 使 Vite 的 dev server 与 dist/ 产物都能直接访问原型，且根目录原型仍是唯一维护源。
import { copyFileSync, mkdirSync, existsSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { dirname, resolve } from 'node:path'

const here = dirname(fileURLToPath(import.meta.url))
const root = resolve(here, '..')
const src = resolve(root, '..', '系统原型_可交互演示.html')
const dstDir = resolve(root, 'public')
const dst = resolve(dstDir, '系统原型_可交互演示.html')

if (!existsSync(src)) {
  console.error('[sync-prototype] prototype not found: ' + src)
  process.exit(1)
}
mkdirSync(dstDir, { recursive: true })
copyFileSync(src, dst)
console.log('[sync-prototype] prototype synced -> public/')
