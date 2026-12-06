import api from './client';

export const fetchFeatures = async () => {
  const { data } = await api.get('/features');
  return data;
};
