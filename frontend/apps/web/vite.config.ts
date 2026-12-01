import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import path from 'node:path';

// Tell Vite: if the browser is asking for an HTML page, serve index.html.
// Only proxy to Spring Boot when it's an API/data call.
const apiProxy = (target = 'http://localhost:8080') => ({
  target,
  changeOrigin: true,
  bypass: (req: any) => {
    if (req.headers.accept?.includes('text/html')) {
      return '/index.html';
    }
  },
});

export default defineConfig({
  base: process.env.VITE_APP_BASE || '/',
  plugins: [react()],
  resolve: {
    alias: {
      '@nv/shared': path.resolve(__dirname, '../../shared'),
    },
  },
  define: {
    global: 'globalThis',
  },
  server: {
  port: 5173,
  strictPort: true,
  proxy: {
    '/auth':        apiProxy(),
    '/admin':       apiProxy(),
    '/identity':    apiProxy(),
    '/elections':   apiProxy(),
    '/offices':     apiProxy(),
    '/parties':     apiProxy(),
    '/candidates':  apiProxy(),
    '/uploads':     apiProxy(),       
    '/voters':      apiProxy(),
    '/ballot':      apiProxy(),
    '/votes':       apiProxy(),
    '/tally':       apiProxy(),
    '/live-results': apiProxy(),
    '/audit':       apiProxy(),
  },
},
});