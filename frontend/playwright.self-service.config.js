import { defineConfig } from '@playwright/test';
export default defineConfig({
  testDir: './tests/browser', testMatch: 'self-service.spec.js', workers: 1,
  outputDir: '../.local-runtime/self-service-browser-results', reporter: [['list']],
  use: { baseURL: 'http://127.0.0.1:5188', channel: 'msedge', headless: true,
    viewport: { width: 1365, height: 900 }, screenshot: 'only-on-failure' },
  webServer: { command: 'npm run preview -- --host 127.0.0.1 --port 5188 --strictPort',
    url: 'http://127.0.0.1:5188', reuseExistingServer: false }
});
