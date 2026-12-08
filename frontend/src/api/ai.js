import api from './client';

// How long the browser waits for an AI answer. Must exceed the API's AI_SERVICE_READ_TIMEOUT, so the API can
// return its own answer or fallback first (checked by ai-service/tests/test_render_config.py).
const DEFAULT_AI_TIMEOUT_MS = 110000;
const configured = Number(import.meta.env.VITE_AI_TIMEOUT_MS);
export const AI_TIMEOUT_MS = Number.isFinite(configured) && configured > 0 ? configured : DEFAULT_AI_TIMEOUT_MS;

export const analyzeSymptoms = async (payload) => {
  const { data } = await api.post('/ai/triage', payload, { timeout: AI_TIMEOUT_MS });
  return data;
};

export const askMedicalRecords = async (patientId, payload) => {
  const { data } = await api.post(`/ai/medical-records/${patientId}/ask`, payload, { timeout: AI_TIMEOUT_MS });
  return data;
};

export const generateClinicalNoteDraft = async (payload) => {
  const { data } = await api.post('/ai/clinical-notes/generate', payload, { timeout: AI_TIMEOUT_MS });
  return data;
};

export const extractPrescriptionDraft = async (file) => {
  const formData = new FormData();
  formData.append('file', file);
  const { data } = await api.post('/ai/prescriptions/extract', formData, {
    timeout: AI_TIMEOUT_MS, headers: { 'Content-Type': 'multipart/form-data' }
  });
  return data;
};

export const transcribeVoice = async (audioBlob, language) => {
  const formData = new FormData();
  formData.append('file', audioBlob, 'symptoms.webm');
  if (language) {
    formData.append('language', language);
  }
  const { data } = await api.post('/ai/voice/transcribe', formData, {
    timeout: AI_TIMEOUT_MS, headers: { 'Content-Type': 'multipart/form-data' }
  });
  return data;
};

export const analyzeFollowUp = async (payload) => {
  const { data } = await api.post('/ai/follow-up/analyze', payload, { timeout: AI_TIMEOUT_MS });
  return data;
};

export const createFollowUpReminder = async (payload) => {
  const { data } = await api.post('/ai/follow-up/reminders', payload, { timeout: AI_TIMEOUT_MS });
  return data;
};

// Opt-in features: the backend answers 404 while the matching flag is off.
export const explainInMyLanguage = async (payload) => {
  const { data } = await api.post('/ai/explain', payload, { timeout: AI_TIMEOUT_MS });
  return data;
};

export const fetchPreVisitSummary = async (appointmentId) => {
  const { data } = await api.get(`/ai/appointments/${appointmentId}/summary`, { timeout: AI_TIMEOUT_MS });
  return data;
};
