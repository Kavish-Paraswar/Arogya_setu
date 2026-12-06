import { registrationErrors, optionalNumber } from '../utils/registration';
import LocalizedText from '../components/LocalizedText';
import { apiError } from '../utils/apiError';
import React, { useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { CheckCircle2, HeartPulse, Mail, MapPinned, Stethoscope, UserRound } from 'lucide-react';
import Brand from '../components/Brand';
import Button from '../components/Button';
import Card from '../components/Card';
import LanguageSelector from '../components/LanguageSelector';
import LocationSelect from '../components/LocationSelect';
import { useAuth } from '../state/AuthContext';
import { useSpecializations } from '../state/useSpecializations';
import { formatLocation } from '../utils/formatters';



const initialForm = {
  name: '',
  email: '',
  role: 'patient',
  password: '',
  confirmPassword: '',
  specializationId: '',
  specializationName: '',
  medicalCouncilName: '',
  medicalCouncilRegistrationNumber: '',
  registrationState: '',
  registrationYear: '',
  qualification: '',
  experienceYears: '',
  consultationFee: '',
  age: '',
  gender: '',
  phone: '',
  address: '',
  bloodGroup: '',
  state: '',
  district: '',
  taluka: '',
  village: ''
};

export default function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();
  const specializations = useSpecializations();
  const [step, setStep] = useState(0);
  const [form, setForm] = useState(initialForm);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const isPatient = form.role === 'patient';
  const isDoctor = form.role === 'doctor';
  const steps = ['Account', isDoctor ? 'Professional Details' : 'Location', 'Profile', 'Review'];
  const [showPassword, setShowPassword] = useState(false);
  const [errors, setErrors] = useState({});
  const locationLabel = useMemo(() => formatLocation(form, 'Select your village location'), [form.state, form.district, form.taluka, form.village]);

  const update = (patch) => setForm((current) => ({ ...current, ...patch }));

  const canContinue = () => Object.keys(registrationErrors(form,step)).length === 0;

  const buildPayload = () => ({
    name: form.name.trim(),
    email: form.email.trim(),
    role: form.role,
    password: form.password,
    specializationId: isDoctor && form.specializationId ? Number(form.specializationId) : undefined,
    specializationName: isDoctor
      ? specializations.find((item) => String(item.id) === String(form.specializationId))?.name || form.specializationName
      : undefined,
    medicalCouncilName: isDoctor ? form.medicalCouncilName : undefined,
    medicalCouncilRegistrationNumber: isDoctor ? form.medicalCouncilRegistrationNumber : undefined,
    registrationState: isDoctor ? form.registrationState : undefined,
    registrationYear: isDoctor && form.registrationYear ? Number(form.registrationYear) : undefined,
    qualification: isDoctor ? form.qualification : undefined,
    experienceYears: isDoctor ? optionalNumber(form.experienceYears) : undefined,
    consultationFee: isDoctor ? optionalNumber(form.consultationFee) : undefined,
    age: isPatient && form.age ? Number(form.age) : undefined,
    gender: isPatient ? form.gender : undefined,
    phone: isPatient ? form.phone : undefined,
    address: isPatient ? form.address : undefined,
    bloodGroup: isPatient ? form.bloodGroup : undefined,
    state: isPatient ? form.state : undefined,
    district: isPatient ? form.district : undefined,
    taluka: isPatient ? form.taluka : undefined,
    village: isPatient ? form.village : undefined
  });

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (step < steps.length - 1) {
      if (!canContinue()) {
        setErrors(registrationErrors(form,step));
        setError('Please complete the required fields before continuing.');
        return;
      }
      setError('');
      setErrors({});
      setStep((current) => current + 1);
      return;
    }

    if (loading) return;
    setErrors({});
    setError('');
    setLoading(true);
    try {
      const user = await register(buildPayload());
      navigate(`/${user.role}`);
    } catch (err) {
      setErrors(err.response?.data?.fieldErrors || {});
      setError(apiError(err, 'We could not create your account. Please check the details.'));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-[#fbf8f1] text-slate-950">
      <header className="mx-auto flex max-w-7xl items-center justify-between px-4 py-4 sm:px-6">
        <Link to="/" aria-label="Arogya Rural home">
          <Brand />
        </Link>
        <LanguageSelector />
      </header>

      <main className="mx-auto grid max-w-7xl gap-8 px-4 pb-10 sm:px-6 lg:grid-cols-[0.8fr_1.2fr]">
        <aside className="space-y-5">
          <div>
            <p className="text-sm font-semibold text-brand-700"><LocalizedText text="Create your account" /></p>
            <h1 className="mt-2 font-display text-4xl font-semibold leading-tight text-slate-950"> <LocalizedText text="Start with your village, then connect to care." /> </h1>
            <p className="mt-4 text-sm leading-6 text-slate-700">
              Patient location helps Arogya Rural show doctor visits near your village. Doctors can publish visits after administrator verification.
            </p>
          </div>
          <Card className="p-4">
            <p className="flex items-center gap-2 text-sm font-semibold text-slate-950">
              <MapPinned size={17} className="text-field-700" aria-hidden="true" /> <LocalizedText text="Current location selection" /> </p>
            <p className="mt-2 text-sm leading-6 text-slate-600">{isPatient ? locationLabel : 'Doctors publish visit locations after login.'}</p>
          </Card>
        </aside>

        <section className="rounded-lg border border-slate-200 bg-white p-5 shadow-card sm:p-7">
          <div className="mb-6 grid grid-cols-2 sm:grid-cols-4 gap-2">
            {steps.map((label, index) => (
              <div
                key=<LocalizedText text={label} />
                className={`rounded-md border px-3 py-2 text-sm font-semibold ${
                  index === step
                    ? 'border-brand-200 bg-brand-50 text-brand-800'
                    : index < step
                      ? 'border-emerald-200 bg-emerald-50 text-emerald-800'
                      : 'border-slate-200 bg-white text-slate-500'
                }`}
              >
                <span className="flex items-center gap-2">
                  {index < step ? <CheckCircle2 size={16} aria-hidden="true" /> : index + 1}
                  <LocalizedText text={label} />
                </span>
              </div>
            ))}
          </div>

          <form onSubmit={handleSubmit} className="space-y-5">
            {step === 0 && (
              <div className="space-y-5">
                <div>
                  <h2 className="font-display text-2xl font-semibold text-slate-950"><LocalizedText text="Basic Information" /></h2>
                  <p className="mt-1 text-sm text-slate-600">Choose the role that matches how you will use Arogya Rural.</p>
                </div>
                <div className="grid gap-3 sm:grid-cols-3">
                  {[
                    ['patient', UserRound, 'Patient', 'Find village visits and book appointments.'],
                    ['doctor', Stethoscope, 'Doctor', 'Apply for professional verification.']

                  ].map(([role, Icon, title, text]) => (
                    <button
                      key={role}
                      type="button"
                      onClick={() => update({ role })}
                      className={`rounded-lg border p-4 text-left ${
                        form.role === role ? 'border-brand-300 bg-brand-50' : 'border-slate-200 bg-white hover:bg-slate-50'
                      }`}
                    >
                      <Icon size={22} className="text-brand-700" aria-hidden="true" />
                      <p className="mt-3 font-semibold text-slate-950">{title}</p>
                      <p className="mt-1 text-sm leading-5 text-slate-600">{text}</p>
                    </button>
                  ))}
                </div>
                <div className="grid gap-4 sm:grid-cols-2">
                  <label className="block text-sm font-medium text-slate-700"> <LocalizedText text="Full name" /> <input
                      autoComplete="name"
                      value={form.name}
                      onChange={(event) => update({ name: event.target.value })}
                      className="mt-1 h-11 w-full rounded-md border border-slate-200 bg-white px-3 text-sm"
                      required
                    />
                  </label>
                  <label className="block text-sm font-medium text-slate-700"> <LocalizedText text="Email" /> <div className="relative mt-1">
                      <Mail className="absolute left-3 top-3.5 h-4 w-4 text-slate-400" aria-hidden="true" />
                      <input
                        type="email"
                        autoComplete="email"
                        value={form.email}
                        onChange={(event) => update({ email: event.target.value })}
                        className="h-11 w-full rounded-md border border-slate-200 bg-white pl-10 pr-3 text-sm"
                        required
                      />
                    </div>
                  </label>
                  <label className="block text-sm font-medium text-slate-700 sm:col-span-2"> <LocalizedText text="Password" /> <input
                      type={showPassword ? 'text' : 'password'}
                      autoComplete="new-password"
                      minLength={6}
                      value={form.password}
                      onChange={(event) => update({ password: event.target.value })}
                      className="mt-1 h-11 w-full rounded-md border border-slate-200 bg-white px-3 text-sm"
                      required
                    />
                  </label>
                  <label className="block text-sm font-medium text-slate-700"><LocalizedText text="Confirm password" /><input type={showPassword ? 'text' : 'password'} autoComplete="new-password" required value={form.confirmPassword} onChange={e=>update({confirmPassword:e.target.value})} className="mt-1 h-11 w-full rounded border px-3" /></label>
                  <label className="flex items-center gap-2 text-sm"><input type="checkbox" checked={showPassword} onChange={e=>setShowPassword(e.target.checked)} /><LocalizedText text="Show password" /></label>
                  {form.confirmPassword && form.confirmPassword!==form.password && <p role="alert" className="text-rose-700"><LocalizedText text="Passwords do not match." /></p>}
                </div>
              </div>
            )}

            {step === 1 && (
              <div className="space-y-5">
                <div>
                  <h2 className="font-display text-2xl font-semibold text-slate-950">
                    {isPatient ? 'Your Location' : 'Role Details'}
                  </h2>
                  <p className="mt-1 text-sm text-slate-600">
                    {isPatient
                      ? 'This location is used to show doctors visiting your village.'
                      : 'Doctors must provide professional registration details for manual review.'}
                  </p>
                </div>

                {isPatient && (
                  <div className="grid gap-4 rounded-lg border border-field-100 bg-field-50 p-4 sm:grid-cols-2">
                    <LocationSelect
                      value={form}
                      onChange={(location) => update(location)}
                      required
                      inputClassName="mt-1 h-11 w-full rounded-md border border-slate-200 bg-white px-3 text-sm disabled:cursor-not-allowed disabled:bg-slate-100 disabled:text-slate-400"
                      labelClassName="text-sm font-medium text-slate-700"
                    />
                  </div>
                )}

                {isDoctor && (
                  <div className="grid gap-4 sm:grid-cols-2">
                    {['medicalCouncilName','medicalCouncilRegistrationNumber','registrationState','registrationYear'].map(key => <label key={key} className="block text-sm font-medium text-slate-700">
                      {{ medicalCouncilName: 'Medical council name', medicalCouncilRegistrationNumber: 'Claimed medical registration number', registrationState: 'Registration state', registrationYear: 'Registration year (optional)' }[key]}
                      <input type={key==='registrationYear'?'number':'text'} required={key!=='registrationYear'} maxLength={255} value={form[key]} onChange={e=>update({[key]:e.target.value})} className="mt-1 h-11 w-full rounded-md border border-slate-200 px-3" />
                    </label>)}
                    <label className="block text-sm font-medium text-slate-700"> <LocalizedText text="Specialization" /> <select
                        value={form.specializationId}
                        onChange={(event) => update({ specializationId: event.target.value })}
                        className="mt-1 h-11 w-full rounded-md border border-slate-200 bg-white px-3 text-sm"
                        required
                      >
                        <option value=""><LocalizedText text="Select specialization" /></option>
                        {specializations.map((item) => (
                          <option key={item.id} value={item.id}>
                            {item.name}
                          </option>
                        ))}
                      </select>
                    </label>
                    <label className="block text-sm font-medium text-slate-700"> <LocalizedText text="Qualification" /> <input
                        value={form.qualification}
                        onChange={(event) => update({ qualification: event.target.value })}
                        className="mt-1 h-11 w-full rounded-md border border-slate-200 bg-white px-3 text-sm"
                        placeholder="MBBS, MD"
                        required
                      />
                    </label>
                    <label className="block text-sm font-medium text-slate-700"> <LocalizedText text="Experience years" /> <input
                        type="number"
                        min="0"
                        value={form.experienceYears}
                        onChange={(event) => update({ experienceYears: event.target.value })}
                        className="mt-1 h-11 w-full rounded-md border border-slate-200 bg-white px-3 text-sm"
                        required
                      />
                    </label>
                    <label className="block text-sm font-medium text-slate-700"> <LocalizedText text="Consultation fee" /> <input
                        type="number"
                        min="0"
                        value={form.consultationFee}
                        onChange={(event) => update({ consultationFee: event.target.value })}
                        className="mt-1 h-11 w-full rounded-md border border-slate-200 bg-white px-3 text-sm"
                        required
                      />
                    </label>
                  </div>
                )}


              </div>
            )}

            {step === 2 && (
              <div className="space-y-5">
                <div>
                  <h2 className="font-display text-2xl font-semibold text-slate-950"><LocalizedText text="Optional Health Profile" /></h2>
                  <p className="mt-1 text-sm text-slate-600"> <LocalizedText text="These details help doctors understand the patient context. You can leave optional fields blank." /> </p>
                </div>
                {isPatient ? (
                  <div className="grid gap-4 sm:grid-cols-2">
                    <label className="block text-sm font-medium text-slate-700"> <LocalizedText text="Age" /> <input
                        type="number"
                        min="0"
                        value={form.age}
                        onChange={(event) => update({ age: event.target.value })}
                        className="mt-1 h-11 w-full rounded-md border border-slate-200 bg-white px-3 text-sm"
                      />
                    </label>
                    <label className="block text-sm font-medium text-slate-700"> <LocalizedText text="Gender" /> <select
                        value={form.gender}
                        onChange={(event) => update({ gender: event.target.value })}
                        className="mt-1 h-11 w-full rounded-md border border-slate-200 bg-white px-3 text-sm"
                      >
                        <option value=""><LocalizedText text="Select" /></option>
                        <option value="Female"><LocalizedText text="Female" /></option>
                        <option value="Male"><LocalizedText text="Male" /></option>
                        <option value="Other"><LocalizedText text="Other" /></option>
                      </select>
                    </label>
                    <label className="block text-sm font-medium text-slate-700"> <LocalizedText text="Phone" /> <input
                        value={form.phone}
                        onChange={(event) => update({ phone: event.target.value })}
                        className="mt-1 h-11 w-full rounded-md border border-slate-200 bg-white px-3 text-sm"
                        placeholder="+91 98765 12345"
                      />
                    </label>
                    <label className="block text-sm font-medium text-slate-700"> <LocalizedText text="Blood group" /> <input
                        value={form.bloodGroup}
                        onChange={(event) => update({ bloodGroup: event.target.value })}
                        className="mt-1 h-11 w-full rounded-md border border-slate-200 bg-white px-3 text-sm"
                        placeholder="O+, A-, B+"
                      />
                    </label>
                    <label className="block text-sm font-medium text-slate-700 sm:col-span-2"> <LocalizedText text="Address" /> <input
                        value={form.address}
                        onChange={(event) => update({ address: event.target.value })}
                        className="mt-1 h-11 w-full rounded-md border border-slate-200 bg-white px-3 text-sm"
                      />
                    </label>
                    <div className="rounded-lg border border-dashed border-slate-300 bg-slate-50 p-4 text-sm leading-6 text-slate-600 sm:col-span-2">
                      You can update your profile and preferred language after creating your account.
                    </div>
                  </div>
                ) : (
                  <Card className="p-4">
                    <p className="font-semibold text-slate-950"><LocalizedText text="Ready to continue" /></p>
                    <p className="mt-2 text-sm leading-6 text-slate-600">
                      Your {form.role} workspace will open after account creation.
                    </p>
                  </Card>
                )}
              </div>
            )}

            {step === 3 && <section className="space-y-3"><h2 className="text-2xl font-semibold"><LocalizedText text="Review your registration" /></h2><dl className="grid gap-3 sm:grid-cols-2">{Object.entries(buildPayload()).filter(([key,v])=>key!=='password' && v!==undefined && v!=='').map(([key,v])=><div key={key}><dt className="text-sm text-slate-500">{key.replace(/([A-Z])/g,' $1')}</dt><dd className="break-words">{String(v)}</dd></div>)}</dl>{isDoctor && <p>Your account starts pending. Complete the certificate submission after signing in; practice services require administrator approval.</p>}</section>}
            {Object.keys(errors).length>0 && <div role="alert" className="rounded bg-rose-50 p-3">{Object.entries(errors).map(([key,message])=><p key={key}>{key}: {message}</p>)}<Button variant="secondary" onClick={()=>setStep(0)}><LocalizedText text="Correct details" /></Button></div>}
            {error && <p className="rounded-md bg-rose-50 px-3 py-2 text-sm font-medium text-rose-700">{error}</p>}

            <div className="flex flex-col-reverse gap-3 border-t border-slate-200 pt-5 sm:flex-row sm:justify-between">
              <Button
                variant="secondary"
                onClick={() => (step === 0 ? navigate('/login') : setStep((current) => current - 1))}
                disabled={loading}
              >
                {step === 0 ? 'Back to login' : 'Back'}
              </Button>
              <Button type="submit" disabled={loading || !canContinue()}>
                {step === steps.length - 1 ? (loading ? 'Creating account...' : 'Create Account') : 'Continue'}
              </Button>
            </div>
          </form>
        </section>
      </main>
    </div>
  );
}
