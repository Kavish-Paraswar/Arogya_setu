import { defineConfig } from '@playwright/test';
export default defineConfig({
  testDir: './tests/browser', testMatch: 'self-service-e2e.spec.js', workers: 1, timeout: 90000,
  outputDir: '../.local-runtime/self-service-e2e-results', reporter: [['list']],
  use: { baseURL: 'http://127.0.0.1:5176', channel: 'msedge', headless: true, viewport: { width: 1365, height: 900 } },
  webServer: { command: 'npm run dev -- --host 127.0.0.1 --port 5176 --strictPort',
    env: { VITE_API_URL: 'http://127.0.0.1:5002/api' },
    url: 'http://127.0.0.1:5176', reuseExistingServer: false }
});
