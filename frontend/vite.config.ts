import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// In dev, the Spring Boot backend runs on :8105 and Vite proxies /api to it.
// Point it elsewhere with API_TARGET, e.g. API_TARGET=http://localhost:8205 (the kind port-forward).
const target = process.env.API_TARGET ?? 'http://localhost:8105'

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5180,
    proxy: {
      '/api': { target, changeOrigin: true },
      // Sign in with Heimdall: the start and the callback are server routes, not React ones.
      '/oauth2': { target },
      '/login/oauth2': { target },
    },
  },
})
