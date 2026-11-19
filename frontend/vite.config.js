import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

const backendTarget = process.env.VITE_BACKEND_TARGET || 'http://localhost:8080'
const configuredHosts = (process.env.VITE_ALLOWED_HOSTS || '')
  .split(',')
  .map(host => host.trim())
  .filter(Boolean)
const allowedHosts = [
  'localhost',
  '127.0.0.1',
  '192.168.1.5',
  '13bh270kx0905.vicp.fun',
  '.vicp.fun',
  ...configuredHosts
]

export default defineConfig({
  plugins: [vue()],
  server: {
    host: '0.0.0.0',
    port: 5174,
    strictPort: true,
    allowedHosts,
    proxy: {
      '/api': backendTarget,
      '/uploads': backendTarget
    }
  }
})
