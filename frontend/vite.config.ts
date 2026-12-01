import { defineConfig } from 'vitest/config'
import react from '@vitejs/plugin-react'

const backendTarget = process.env.VITE_BACKEND_URL || 'http://localhost:8081'

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: backendTarget,
        changeOrigin: true,
      },
      '/gateway': {
        target: backendTarget,
        changeOrigin: true,
      },
      '/actuator': {
        target: backendTarget,
        changeOrigin: true,
      },
      '/swagger-ui': {
        target: backendTarget,
        changeOrigin: true,
      },
      '/api-docs': {
        target: backendTarget,
        changeOrigin: true,
      },
    },
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/test/setup.ts'],
  },
  build: {
    outDir: 'dist',
    sourcemap: true,
  },
})
