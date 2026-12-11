import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  devtools: {
    apply: 'serve',
  },
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/v1/user/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
      '/api/payroll': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})
