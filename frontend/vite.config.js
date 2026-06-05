import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 本機 `npm run dev` 時，將 /api 代理到後端 8080；
// 容器部署時則由 Nginx 反向代理，前端僅呼叫同源 /api。
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true
      }
    }
  }
})
