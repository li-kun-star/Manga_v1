import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 开发态走代理，浏览器始终同源，Spring Session 的 JSESSIONID 不会丢。
// 生产构建产物在 dist/，部署时把 /api 反向代理到后端即可保持同源。
export default defineConfig({
  plugins: [vue()],
  server: {
    host: '0.0.0.0',
    port: 5173,
    strictPort: true,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/api/, '')
      }
    }
  },
  preview: {
    host: '0.0.0.0',
    port: 4173,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/api/, '')
      }
    }
  }
})
