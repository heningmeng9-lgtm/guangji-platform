import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig(({ mode }) => {
  const { GUANGJI_DEV_API_TARGET } = loadEnv(mode, process.cwd(), 'GUANGJI_DEV_')
  return {
    plugins: [vue()],
    server: { proxy: { '/api': GUANGJI_DEV_API_TARGET || 'http://127.0.0.1:18080' } },
  }
})
