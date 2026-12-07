import { test, expect } from '@playwright/test';

// UI-only fixture: every API request is intercepted. No working backend or patient is contacted.
test('patient requests, verifies and navigates a mock keypad call on desktop and mobile', async ({ page }) => {
  const user = { id: 90001, name: 'Synthetic Patient', role: 'patient', email: 'synthetic@example.test' };
  const prefs = { phone: '+14155552671', language: 'en', timezone: 'Asia/Kolkata', windowStart: '00:00', windowEnd: '23:59', consent: true, verifiedAt: '2026-12-04T00:00:00Z', verificationMethod: 'SIMULATED' };
  const overview = { jobs: [], followups: [], callbacks: [], proposals: [], mode: 'mock', callingEnabled: true, simulationAllowed: true, totalJobs: 0, pages: 0, metrics: {} };
  let call = { jobId: 20, attemptId: 30, mode: 'mock', jobState: 'IN_PROGRESS', state: 'VERIFY', step: 0, verified: false, ended: false, prompt: 'Enter the six digit code shown in your signed-in patient portal.' };
  const errors = []; page.on('pageerror', e => errors.push(e.message));
  await page.addInitScript(({ user }) => { localStorage.setItem('shr-token', 'synthetic-ui-fixture'); localStorage.setItem('shr-user', JSON.stringify(user)); }, { user });
  await page.route('**/api/**', async route => {
    const path = new URL(route.request().url()).pathname;
    const method = route.request().method();
    let body;
    if (path === '/api/auth/me') body = { user };
    else if (path === '/api/voice/preferences') body = prefs;
    else if (path === '/api/voice') body = overview;
    else if (path === '/api/notifications') body = [];
    else if (path === '/api/voice/self-service' && method === 'POST') body = { jobId: 20, verificationCode: '012345', expiresAt: '2099-12-04T10:10:00Z', mode: 'mock' };
    else if (path === '/api/voice/self-service/20') body = call;
    else if (path === '/api/voice/self-service/20/keypad') {
      const input = route.request().postDataJSON();
      if (call.state === 'VERIFY') {
        expect(input).toEqual({ step: 0, digits: '012345' });
        call = { ...call, state: 'MENU', step: 1, verified: true, prompt: 'Press 1 for previous medical history, 2 to book a village appointment, 3 for village doctor visits, 4 for upcoming appointments, 5 for a staff callback, 8 to repeat, or 9 to end the call.' };
      } else {
        expect(input).toEqual({ step: 1, digits: '9' });
        call = { ...call, state: 'ENDED', jobState: 'SUCCEEDED', ended: true, prompt: '' };
      }
      body = call;
    } else return route.abort();
    return route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(body) });
  });
  await page.goto('/communications');
  await expect(page.getByRole('heading', { name: 'Call Agent', exact: true })).toBeVisible();
  await page.getByRole('button', { name: 'Call Me', exact: true }).click();
  await expect(page.getByLabel('Call verification code')).toHaveText('012345');
  await page.getByLabel('Enter verification code').fill('012345');
  await page.getByRole('button', { name: 'Verify demo call' }).click();
  await expect(page.getByText('Call verified.', { exact: true })).toBeVisible();
  await expect(page.getByLabel('Call verification code')).toHaveCount(0);
  await page.getByRole('heading', { name: 'Call Agent', exact: true }).scrollIntoViewIfNeeded();
  await page.screenshot({ path: '../.local-runtime/self-service-desktop.png' });
  await page.setViewportSize({ width: 390, height: 844 });
  await page.getByRole('button', { name: 'Press 9', exact: true }).scrollIntoViewIfNeeded();
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(true);
  await page.screenshot({ path: '../.local-runtime/self-service-mobile.png' });
  await page.getByRole('button', { name: 'Press 9', exact: true }).click();
  await expect(page.getByText(/session ended/)).toBeVisible();
  expect(errors).toEqual([]);
});
