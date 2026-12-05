export const optionalNumber = value => value === '' || value == null ? undefined : Number(value);
export function registrationErrors(form, step) {
  const errors = {};
  if (step === 0) {
    if (!form.name?.trim()) errors.name = 'Full name is required.';
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email?.trim() || '')) errors.email = 'Enter a valid email address.';
    if (!form.password || form.password.length < 6) errors.password = 'Use at least 6 characters.';
    else if (new TextEncoder().encode(form.password).length > 72) errors.password = 'Password exceeds the 72-byte limit.';
    if (form.confirmPassword !== form.password) errors.confirmPassword = 'Passwords do not match.';
    if (!['patient','doctor'].includes(form.role)) errors.role = 'Select patient or doctor.';
  }
  if (step === 1 && form.role === 'patient') {
    for (const field of ['state','district','taluka','village']) if (!form[field]?.trim()) errors[field] = 'This location is required.';
  }
  if (step === 1 && form.role === 'doctor') {
    for (const field of ['specializationId','qualification','medicalCouncilName','medicalCouncilRegistrationNumber','registrationState']) if (!String(form[field]??'').trim()) errors[field] = 'This professional detail is required.';
    for (const field of ['experienceYears','consultationFee']) {
      const number=optionalNumber(form[field]);
      if (number === undefined || !Number.isFinite(number) || number < 0) errors[field] = 'Enter zero or a positive number.';
    }
    if (form.experienceYears !== '' && !Number.isInteger(Number(form.experienceYears))) errors.experienceYears = 'Enter whole years.';
  }
  return errors;
}
