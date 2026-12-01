import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// vite config, local port 3000 pe chalta h
export default defineConfig({
  plugins: [react()],
  server: {
    port: 3000,
    open: false
  }
})

