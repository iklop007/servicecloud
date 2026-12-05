import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 开发环境经网关(9090)访问后端, 与生产同源部署保持一致
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      '/api': { target: 'http://127.0.0.1:9090', changeOrigin: true },
      '/open': { target: 'http://127.0.0.1:9090', changeOrigin: true },
      '/ws': { target: 'http://127.0.0.1:9090', ws: true }
    }
  }
})
