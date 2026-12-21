import { defineConfig } from 'vite'

// 前端开发服务器：5173；/api 全部代理到 SpringBoot 后端 8080。
// 生产部署时由 Nginx / 网关把 /api 反向代理到后端，前端静态资源直接托管 dist/。
export default defineConfig({
  server: {
    port: 5173,
    strictPort: false,
    proxy: {
      '/api': {
        target: process.env.VITE_PROXY_TARGET || 'http://localhost:8080',
        changeOrigin: true
      }
    }
  },
  preview: { port: 4173 },
  publicDir: 'public',
  build: {
    outDir: 'dist',
    emptyOutDir: true,
    sourcemap: false
  }
})
