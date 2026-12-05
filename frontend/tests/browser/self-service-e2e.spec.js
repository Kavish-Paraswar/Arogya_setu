import { test, expect } from '@playwright/test';
const api = 'http://127.0.0.1:5002/api';

// Requires the guarded voice-demo profile and its isolated MySQL instance on 13307.
// Uses only synthetic accounts, and refuses a live provider before any mutation.
test('real patient portal verifies a mock call and books a database-backed appointment', async ({ page, request }) => {
  async function login(role) {
    const response = await request.post(`${api}/auth/login`, { data: { email: `voice.${role}@example.test`, password: 'VoiceDemo2026!' } });
    expect(response.ok()).toBeTruthy();
    return { Authorization: `Bearer ${(await response.json()).token}` };
  }
  const patient = await login('patient');
  const initial = await (await request.get(`${api}/voice`, { headers: patient })).json();
  expect(initial.mode).toBe('mock'); expect(initial.simulationAllowed).toBe(true);
  const admin = await login('admin'), doctor = await login('doctor');
  expect((await request.post(`${api}/voice/control`, { headers: admin, data: { enabled: true } })).ok()).toBeTruthy();
  const pref = await (await request.get(`${api}/voice/preferences`, { headers: patient })).json();
  const preferences = { phone: pref.phone || '+14155552671', language: 'en', timezone: 'UTC', windowStart: '00:00', windowEnd: '23:59', consent: true };
  // Revoke first to cancel older synthetic jobs and release their attempts through the worker.
  expect((await request.put(`${api}/voice/preferences`, { headers: patient, data: { ...preferences, consent: false } })).ok()).toBeTruthy();
  expect((await request.post(`${api}/voice/patients/${pref.patientId}/verify`, { headers: admin, data: { value: 'Synthetic self-service browser test' } })).ok()).toBeTruthy();
  expect((await request.post(`${api}/voice/patients/${pref.patientId}/review-suppression`, { headers: admin, data: { value: 'Synthetic self-service browser test' } })).ok()).toBeTruthy();
  expect((await request.put(`${api}/voice/preferences`, { headers: patient, data: preferences })).ok()).toBeTruthy();
  const place = { state: 'Synthetic State', district: 'Synthetic District', taluka: 'Synthetic Taluka', village: `Self Service ${Date.now()}` };
  expect((await request.patch(`${api}/account/profile`, { headers: patient, data: { name: 'Synthetic Voice Patient', ...place } })).ok()).toBeTruthy();
  const future = new Date(); future.setDate(future.getDate() + 5);
  const date = future.toISOString().slice(0,10);
  const minute = String(new Date().getMinutes()).padStart(2,'0');
  const slotResponse = await request.post(`${api}/availability`, { headers: doctor, data: { ...place, availableDate: date, startTime: `14:${minute}`, endTime: `15:${minute}` } });
  expect(slotResponse.ok(), await slotResponse.text()).toBeTruthy();
  const slot = await slotResponse.json();
  const errors = []; page.on('pageerror', e => errors.push(e.message));
  await page.goto('/login');
  await page.getByLabel('Email', { exact: true }).fill('voice.patient@example.test');
  await page.getByLabel('Password', { exact: true }).fill('VoiceDemo2026!');
  await page.getByRole('button', { name: 'Sign in', exact: true }).click();
  await expect(page).toHaveURL(/\/patient$/);
  await page.goto('/communications');
  await page.getByRole('button', { name: 'Call Me', exact: true }).click();
  const code = await page.getByLabel('Call verification code').textContent();
  await page.getByLabel('Enter verification code').waitFor({ timeout: 35000 });
  await page.getByLabel('Enter verification code').fill(code.trim());
  await page.getByRole('button', { name: 'Verify demo call' }).click();
  await expect(page.getByText('Call verified.', { exact: true })).toBeVisible();
  await page.getByRole('button', { name: 'Press 3', exact: true }).click();
  await expect(page.getByLabel('Current call prompt')).toContainText(place.village);
  await page.getByRole('button', { name: 'Press 0', exact: true }).click();
  await page.getByRole('button', { name: 'Press 2', exact: true }).click();
  await expect(page.getByLabel('Current call prompt')).toContainText(place.village);
  await page.getByRole('button', { name: 'Press 1', exact: true }).click();
  await expect(page.getByLabel('Current call prompt')).toContainText('Press 1 to confirm');
  await page.getByRole('button', { name: 'Press 1', exact: true }).click();
  await expect(page.getByLabel('Current call prompt')).toContainText('booked successfully');
  const result = await (await request.get(`${api}/appointments`, { headers: patient })).json();
  expect(result.filter(a => a.appointmentDate === date && a.appointmentTime.startsWith(`14:${minute}`) && a.doctorId === slot.doctorId)).toHaveLength(1);
  await page.screenshot({ path: '../.local-runtime/self-service-real-backend.png', fullPage: true });
  await page.getByRole('button', { name: 'Press 9', exact: true }).click();
  await expect(page.getByText(/session ended/)).toBeVisible();
  expect((await (await request.get(`${api}/voice/preferences`, { headers: patient })).json()).consent).toBe(true);
  expect(errors).toEqual([]);
});
