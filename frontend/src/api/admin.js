import api from './client';
export const adminGet = async (path, params = {}) => (await api.get(`/admin/${path}`, { params })).data;
export const adminAction = async (path, body = {}, method = 'post') => (await api[method](`/admin/${path}`, body)).data;
export async function downloadFile(path, filename, view = false) {
  const { data } = await api.get(path, { responseType: 'blob' });
  const url = URL.createObjectURL(data);
  if (view) window.open(url, '_blank', 'noopener,noreferrer');
  else { const a = document.createElement('a'); a.href = url; a.download = filename; a.click(); }
  setTimeout(() => URL.revokeObjectURL(url), 60000);
}
