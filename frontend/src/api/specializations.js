import api from './client';

export const fetchSpecializations = async () => {
  const { data } = await api.get('/specializations');
  return data;
};
