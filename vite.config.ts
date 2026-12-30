import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { serve } from './server.ts'

export default defineConfig({
  root: 'web',
  plugins: [
    vue(),
    {
      name: 'sesame-api',
      configureServer(server) {
        server.middlewares.use((req, res, next) => {
          const path = req.url?.split('?')[0]
          if (path === '/api/photos' || path?.startsWith('/photos/')) {
            void serve(req, res)
          } else {
            next()
          }
        })
      }
    }
  ],
  server: {
    host: '127.0.0.1',
    port: Number(process.env.PORT || 8787),
    strictPort: true,
    fs: { allow: ['.', '../node_modules/.vite'] }
  },
  build: {
    outDir: '../dist',
    emptyOutDir: true,
    // Keep the local server's four public web routes and same-origin CSP.
    assetsInlineLimit: 0,
    cssCodeSplit: false,
    rollupOptions: {
      output: { entryFileNames: 'app.js', assetFileNames: '[name][extname]' }
    }
  }
})
