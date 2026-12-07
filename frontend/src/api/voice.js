import api from './client';

export const getVoiceOverview = (page = 0) => api.get('/voice', { params: { page } }).then(r => r.data);
export const getVoicePreferences = () => api.get('/voice/preferences').then(r => r.data);
export const saveVoicePreferences = data => api.put('/voice/preferences', data).then(r => r.data);
export const getVoiceDashboard = () => api.get('/voice/dashboard').then(r => r.data);
export const voiceAction =(path, value) => api.post(`/voice/${path}`, value).then(r => r.data);
export async function downloadVoiceMetrics() {
  const response = await api.get('/voice/export', { responseType: 'blob' });
  const url = URL.createObjectURL(response.data);
  const link = document.createElement('a'); link.href = url; link.download = 'voice-metrics.csv'; link.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
