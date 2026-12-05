/// <reference types="vitest/config" />
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Alle Backend-Pfade; im Dev-Server (npm run dev, Port 5173) werden sie an Spring Boot (27000) weitergereicht,
// damit Session-Cookie und CSRF wie im Betrieb funktionieren (gleicher Origin aus Sicht des Browsers).
const BACKEND = 'http://localhost:27000';
const API_PATHS = ['/players', '/teams', '/coaches', '/stadiums', '/skills', '/pets', '/stats', '/agent',
  '/auth', '/login', '/logout', '/swagger-ui', '/v3', '/h2-console'];

export default defineConfig({
  plugins: [react()],
  build: {
    // Spring Boot liefert alles unter src/main/resources/static aus (Ordner ist in .gitignore)
    outDir: '../src/main/resources/static',
    emptyOutDir: true
  },
  server: {
    port: 5173,
    proxy: Object.fromEntries(API_PATHS.map(p => [p, { target: BACKEND, changeOrigin: false }]))
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: './src/test/setup.ts',
    css: false
  }
});
