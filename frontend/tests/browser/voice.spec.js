import { test, expect } from '@playwright/test';
const api = 'http://127.0.0.1:5002/api';
// Release earlier synthetic attempts through the same authorized cancellation API.
// Otherwise a previous relay-only test may hold concurrency until reconciliation.
test.beforeEach(async ({ request }) => {
  const login = await request.post(`${api}/auth/login`, { data: { email: 'voice.patient@example.test', password: 'VoiceDemo2026!' } });
  expect(login.ok()).toBeTruthy();
  const headers = { Authorization: `Bearer ${(await login.json()).token}` };
  const overview = await (await request.get(`${api}/voice`, { headers })).json();
  expect(overview.mode).toBe('mock'); expect(overview.simulationAllowed).toBe(true);
  const prefs = await (await request.get(`${api}/voice/preferences`, { headers })).json();
  expect((await request.put(`${api}/voice/preferences`, { headers, data: {
    phone: prefs.phone, language: 'en', timezone: 'UTC', windowStart: '00:00', windowEnd: '23:59', consent: false
  } })).ok()).toBeTruthy();
});
test('real browser preferences, scheduler response, callback and opt-out on isolated demo', async ({ page, request }) => {
  const login = await request.post(`${api}/auth/login`, { data: { email: 'voice.patient@example.test', password: 'VoiceDemo2026!' } });
  expect(login.ok()).toBeTruthy(); const token = (await login.json()).token;
  const headers = { Authorization: `Bearer ${token}` };
  const initial = await (await request.get(`${api}/voice`, { headers })).json();
  expect(initial.mode).toBe('mock'); expect(initial.simulationAllowed).toBe(true);
  const errors = []; page.on('pageerror', e => errors.push(e.message));
  await page.goto('/login');
  await page.getByLabel('Email', { exact: true }).fill('voice.patient@example.test');
  await page.getByLabel('Password', { exact: true }).fill('VoiceDemo2026!');
  await page.getByRole('button', { name: 'Sign in', exact: true }).click();
  await expect(page).toHaveURL(/\/patient$/);
  await page.goto('/communications');
  await expect(page.getByText('SIMULATED — no telephone call is placed').first()).toBeVisible();
  await expect(page.getByRole('button', { name: 'Attest contact verification' })).toHaveCount(0);
  await page.getByLabel('Timezone', { exact: true }).fill('UTC');
  await page.getByRole('combobox', { name: /Calling language/ }).selectOption('en');
  await page.getByLabel('Call after', { exact: true }).fill('00:00');
  await page.getByLabel('Call before', { exact: true }).fill('23:59');
  await page.getByRole('checkbox').check();
  await page.getByRole('button', { name: 'Save preferences', exact: true }).click();
  await expect(page.getByRole('status').filter({ hasText: 'Saved successfully.' })).toBeVisible();
  await page.getByRole('button', { name: 'Simulate verification (development only)', exact: true }).click();
  await expect(page.getByText(/Contact verification: SIMULATED/)).toBeVisible();
  const prefs = await (await request.get(`${api}/voice/preferences`, { headers })).json();
  expect(prefs.language).toBe('en'); expect(prefs.timezone).toBe('UTC');
  const doctor = await (await request.post(`${api}/auth/login`, { data: { email: 'voice.doctor@example.test', password: 'VoiceDemo2026!' } })).json();
  const doctorHeaders = { Authorization: `Bearer ${doctor.token}` };
  const approved = await request.post(`${api}/ai/follow-up/reminders`, { headers: doctorHeaders, data: {
    patientId: prefs.patientId, followUpDate: new Date().toISOString().slice(0, 10),
    reminderMessage: `Synthetic browser follow-up ${Date.now()}`, reason: 'Browser verification only'
  } });
  expect(approved.ok()).toBeTruthy();
  await expect(async () => {
    await page.getByRole('button', { name: 'Refresh', exact: true }).click();
    await expect(page.getByRole('button', { name: 'Simulate response', exact: true }).first()).toBeVisible({ timeout: 1000 });
  }).toPass({ timeout: 30000 });
  await page.getByRole('button', { name: 'Simulate response', exact: true }).first().click();
  await expect(page.getByText(/callback requested/).first()).toBeVisible();
  await page.screenshot({ path: '../.local-runtime/voice-browser-desktop.png', fullPage: true });
  await page.setViewportSize({ width: 390, height: 844 });
  await expect(page.getByRole('button', { name: 'Withdraw calling consent', exact: true })).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
  await page.screenshot({ path: '../.local-runtime/voice-browser-mobile.png', fullPage: true });
  await page.getByRole('button', { name: 'Withdraw calling consent', exact: true }).click();
  await expect(page.getByRole('checkbox')).not.toBeChecked();
  const after = await (await request.get(`${api}/voice/preferences`, { headers })).json();
  expect(after.consent).toBe(false); expect(errors).toEqual([]);
  await page.reload(); await expect(page.getByRole('checkbox')).not.toBeChecked();
  await page.setViewportSize({ width: 1365, height: 900 });
  await page.getByRole('combobox', { name: 'Language', exact: true }).selectOption('hi');
  await expect(page.getByRole('heading', { name: 'कॉल और फॉलो-अप', exact: true })).toBeVisible();
  await expect(page.getByText('कॉलबैक का अनुरोध').first()).toBeVisible();
});

test('patient confirms an exact server proposal through the real browser', async ({ page, request }) => {
  async function login(role) {
    const result=await request.post(`${api}/auth/login`,{data:{email:`voice.${role}@example.test`,password:'VoiceDemo2026!'}});
    expect(result.ok()).toBeTruthy();return {Authorization:`Bearer ${(await result.json()).token}`};
  }
  const patient=await login('patient'),doctor=await login('doctor');
  const initial=await (await request.get(`${api}/voice`,{headers:patient})).json();expect(initial.mode).toBe('mock');expect(initial.simulationAllowed).toBe(true);
  const prefs=await (await request.get(`${api}/voice/preferences`,{headers:patient})).json();
  expect((await request.put(`${api}/voice/preferences`,{headers:patient,data:{phone:prefs.phone,language:'en',timezone:'UTC',windowStart:'00:00',windowEnd:'23:59',consent:true}})).ok()).toBeTruthy();
  await request.post(`${api}/voice/preferences/simulate-verification`,{headers:patient});
  const source=(await (await request.get(`${api}/appointments`,{headers:patient})).json()).find(a=>a.status==='booked');expect(source).toBeTruthy();
  const target=new Date(Date.now()+4*86400000).toISOString().slice(0,10),suffix=new Date().toISOString().slice(14,19);
  const slotResponse=await request.post(`${api}/availability`,{headers:doctor,data:{availableDate:target,startTime:`10:${suffix}`,endTime:`11:${suffix}`,state:'Synthetic State',district:'Synthetic District',taluka:'Synthetic Taluka',village:'Browser Proposal Clinic'}});
  expect(slotResponse.ok()).toBeTruthy();const slot=await slotResponse.json();
  const reminder=await request.post(`${api}/ai/follow-up/reminders`,{headers:doctor,data:{patientId:prefs.patientId,sourceAppointmentId:source.id,followUpDate:new Date().toISOString().slice(0,10),reminderMessage:`Synthetic browser proposal ${Date.now()}`,reason:'Synthetic only'}});expect(reminder.ok()).toBeTruthy();
  let attempt;
  await expect(async()=>{const data=await (await request.get(`${api}/voice`,{headers:patient})).json();attempt=data.jobs[0].attempts.find(a=>!a.endedAt);expect(attempt).toBeTruthy();}).toPass({timeout:30000});
  const issuedResponse=await request.post(`${api}/voice/attempts/${attempt.id}/conversation-session`,{headers:patient});expect(issuedResponse.ok()).toBeTruthy();const issued=await issuedResponse.json();
  const gatewayHeaders={'X-Voice-Agent-Secret':'synthetic-local-demo-agent-secret-2026','X-Voice-Session':issued.token};
  async function agent(operation,extra={}) {const response=await request.post(`${api}/voice-agent/${operation}`,{headers:gatewayHeaders,data:{callSid:issued.callSid,...extra}});expect(response.ok()).toBeTruthy();return response.json();}
  await agent('connect');await agent('turn',{turn:1});
  const proposal=await agent('tool',{turn:1,name:'propose_reschedule',arguments:{slotId:slot.id}});
  await page.goto('/login');await page.getByLabel('Email',{exact:true}).fill('voice.patient@example.test');await page.getByLabel('Password',{exact:true}).fill('VoiceDemo2026!');await page.getByRole('button',{name:'Sign in',exact:true}).click();await expect(page).toHaveURL(/\/patient$/);
  await page.goto('/communications');await expect(page.getByRole('heading',{name:'Proposed appointment changes'})).toBeVisible();
  await expect(page.getByText(/Browser Proposal Clinic/)).toBeVisible();
  page.once('dialog',dialog=>{expect(dialog.message()).toContain(target);return dialog.accept();});
  await page.getByRole('button',{name:'Confirm appointment change',exact:true}).click();
  await expect(page.getByRole('heading',{name:'Proposed appointment changes'})).toHaveCount(0);
  const changed=(await (await request.get(`${api}/appointments`,{headers:patient})).json()).find(a=>a.id===source.id);
  expect(changed.appointmentDate).toBe(target);expect(changed.status).toBe('booked');
  await agent('close');
  await page.goto('/admin');await expect(page).toHaveURL('http://127.0.0.1:5176/');
});
