// Destinations are an allowlist. Never accept a URL supplied in notification text.
export function notificationDestination(type, role) {
  if (type === 'appointment') return role === 'admin' ? '/admin/appointments' : '/appointments';
  if (type === 'verification') return role === 'admin' ? '/admin/doctors' : role === 'doctor' ? '/doctor' : '/profile';
  if (type === 'billing') return role === 'admin' ? '/admin/invoices' : role === 'patient' ? '/receipts' : '/profile';
  return '/profile';
}
