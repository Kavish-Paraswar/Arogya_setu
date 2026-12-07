import test from 'node:test';
import assert from 'node:assert/strict';
import { validateVoicePreferences, voicePreferencePayload, activeVoiceJob } from '../src/utils/voice.js';
import { voiceCopy } from '../src/i18n/voice.js';
const valid = { phone: '+919876543210', language: 'mr', timezone: 'Asia/Kolkata', windowStart: '09:00', windowEnd: '18:00', consent: false };
test('communication preferences validate timezone, international number and window', () => {
  assert.equal(validateVoicePreferences(valid), null);
  assert.equal(validateVoicePreferences({ ...valid, timezone: 'not-a-zone' }), 'timezone');
  assert.equal(validateVoicePreferences({ ...valid, phone: '9876543210' }), 'phone');
  assert.equal(validateVoicePreferences({ ...valid, windowEnd: '09:00' }), 'window');
  assert.equal(validateVoicePreferences({ ...valid, windowStart: '22:00', windowEnd: '06:00' }), null);
});
test('preference payload cannot submit verification or patient identity', () => {
  const payload = voicePreferencePayload({ ...valid, patientId: 99, verificationMethod: 'STAFF_ATTESTED', verifiedAt: 'now' });
  assert.equal(payload.consent, false);assert.equal(payload.patientId, undefined);assert.equal(payload.verificationMethod, undefined);
});
test('all calling interface languages contain the same copy keys', () => {
  for (const lang of ['hi', 'mr']) assert.deepEqual(Object.keys(voiceCopy[lang]).sort(), Object.keys(voiceCopy.en).sort());
});
test('uncertain dispatch remains active for cancellation, exhausted does not', () => {
  assert.equal(activeVoiceJob('DISPATCH_UNKNOWN'), true);assert.equal(activeVoiceJob('EXHAUSTED'), false);
});
