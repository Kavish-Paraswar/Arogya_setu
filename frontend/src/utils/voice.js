export function validateVoicePreferences(value) {
  if (!/^\+[1-9]\d{7,14}$/.test((value.phone || '').replace(/[\s()-]/g, ''))) return 'phone';
  if (!['en', 'hi', 'mr'].includes(value.language)) return 'language';
  try { new Intl.DateTimeFormat('en', { timeZone: value.timezone }).format(); } catch { return 'timezone'; }
  if (!value.windowStart || !value.windowEnd || value.windowStart === value.windowEnd) return 'window';
  return null;
}
export function voicePreferencePayload(value) {
  return { phone: value.phone, language: value.language, timezone: value.timezone,
    windowStart: value.windowStart, windowEnd: value.windowEnd, consent: Boolean(value.consent) };
}
export const activeVoiceJob = state => ['PENDING', 'CLAIMED', 'DISPATCHING', 'IN_PROGRESS', 'RETRY_SCHEDULED', 'DISPATCH_UNKNOWN'].includes(state);
