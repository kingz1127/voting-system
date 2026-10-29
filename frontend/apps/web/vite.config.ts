import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import path from 'node:path';

export default defineConfig({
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
  },
});