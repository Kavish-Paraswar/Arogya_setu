import api from './client';

export const analyzeSymptoms = async (payload) => {
  const { data } = await api.post('/ai/triage', payload, { timeout: 90000 });
  return data;
};

export const askMedicalRecords = async (patientId, payload) => {
  const { data } = await api.post(`/ai/medical-records/${patientId}/ask`, payload, { timeout: 90000 });
  return data;
};

export const generateClinicalNoteDraft = async (payload) => {
  const { data } = await api.post('/ai/clinical-notes/generate', payload, { timeout: 90000 });
  return data;
};

export const extractPrescriptionDraft = async (file) => {
  const formData = new FormData();
  formData.append('file', file);
  const { data } = await api.post('/ai/prescriptions/extract', formData, {
    timeout: 90000, headers: { 'Content-Type': 'multipart/form-data' }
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
    timeout: 90000, headers: { 'Content-Type': 'multipart/form-data' }
  });
  return data;
};

export const analyzeFollowUp = async (payload) => {
  const { data } = await api.post('/ai/follow-up/analyze', payload, { timeout: 90000 });
  return data;
};

export const createFollowUpReminder = async (payload) => {
  const { data } = await api.post('/ai/follow-up/reminders', payload, { timeout: 90000 });
  return data;
};

// Opt-in features: the backend answers 404 while the matching flag is off.
export const explainInMyLanguage = async (payload) => {
  const { data } = await api.post('/ai/explain', payload, { timeout: 90000 });
  return data;
};

export const fetchPreVisitSummary = async (appointmentId) => {
  const { data } = await api.get(`/ai/appointments/${appointmentId}/summary`, { timeout: 90000 });
  return data;
};
