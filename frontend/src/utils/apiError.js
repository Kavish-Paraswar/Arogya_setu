export function apiError(error, fallback = 'Something went wrong. Please try again.') {
  if (error?.code === 'ECONNABORTED' || error?.code === 'ETIMEDOUT') return 'The request timed out. Check the connection and try again.';
  if (!error?.response && (error?.request || error?.code === 'ERR_NETWORK')) return 'Cannot reach the server. Check your internet connection and make sure the backend is running.';
  if (error?.response?.status === 429) return 'Too many attempts. Please wait one minute and try again.';
  return error?.response?.data?.message || fallback;
}
export const fieldErrors = error => error?.response?.data?.fieldErrors || {};
