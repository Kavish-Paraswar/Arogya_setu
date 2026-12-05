import { test } from 'node:test';
import assert from 'node:assert/strict';
import { voiceTerm, translatedVoiceTerms } from '../src/i18n/voiceTerms.js';
test('all communication status terms have Hindi and Marathi labels', () => {
  for (const value of translatedVoiceTerms) for (const lang of ['hi', 'mr']) {
    assert.match(voiceTerm(value, lang), /[\u0900-\u097f]/);
    assert.ok(!voiceTerm(value, lang).includes(value));
  }
  assert.equal(voiceTerm('ATTENDANCE_CONFIRMED', 'en'), 'attendance confirmed');
});
