import { defineConfig } from '@playwright/test';
export default defineConfig({
  testDir: './tests/browser', testMatch: 'voice.spec.js', workers: 1, timeout: 90000,
  outputDir: '../.local-runtime/voice-browser-results',
  reporter: [['list']],
  use: { baseURL: 'http://127.0.0.1:5176', channel: 'msedge', headless: true,
    viewport: { width: 1365, height: 900 }, screenshot: 'only-on-failure' }
});
