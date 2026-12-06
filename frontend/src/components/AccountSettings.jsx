import LocalizedText from './LocalizedText';
import React, { useState } from 'react';
import api from '../api/client';
import { apiError } from '../utils/apiError';
import { useAuth } from '../state/AuthContext';
import { useLocale } from '../state/LocaleContext';
import Button from './Button';
import { useToast } from './Toast';
import LocationSelect from './LocationSelect';
import { useFeatures } from '../state/useFeatures';
export default function AccountSettings() {
  const { user, refreshUser, logout } = useAuth(); const { setLanguage }=useLocale(); const features=useFeatures(); const toast=useToast();
  const [form,setForm]=useState({name:user.name,preferredLanguage:user.preferredLanguage||'en',...(user.patientProfile||{})});
  const [password,setPassword]=useState({currentPassword:'',newPassword:'',confirm:''});
  const [error,setError]=useState(''),[message,setMessage]=useState(''),[busy,setBusy]=useState(false),[errors,setErrors]=useState({});
  const save=async(e)=>{e.preventDefault();if(busy)return;setBusy(true);setError('');setErrors({});try{const {id,userId,...payload}=form;await api.patch('/account/profile',payload);await refreshUser();setLanguage(form.preferredLanguage);setMessage('Profile updated. Historical appointment details are unchanged.');toast.show('Profile saved');}catch(e){setError(apiError(e));setErrors(e.response?.data?.fieldErrors||{});}finally{setBusy(false);}};
  const changePassword=async(e)=>{e.preventDefault();if(password.newPassword!==password.confirm){setError('Passwords do not match.');return;}setBusy(true);setError('');try{await api.post('/account/password',password);logout();}catch(e){setError(apiError(e));}finally{setBusy(false);}};
  return <section className="overflow-hidden rounded-panel border border-line bg-white">
    <div className="border-b border-line px-5 py-4"><h2 className="text-lg font-semibold text-slate-950"><LocalizedText text="Edit profile" /></h2>
      {error&&<p role="alert" className="mt-3 rounded-md border border-danger-600/20 bg-danger-50 px-3 py-2 text-sm text-danger-700">{error}</p>}{message&&<p role="status" className="mt-3 rounded-md border border-success-600/20 bg-success-50 px-3 py-2 text-sm text-success-700">{message}</p>}</div>
    <form onSubmit={save} className="divide-y divide-line">
      <SettingsRow title="Profile" text="Your name and health details, as doctors see them.">
        <div className="grid gap-4 sm:grid-cols-2">{['name',...(user.role==='patient'?['age','gender','phone','address','bloodGroup',...(features.allergyCheck?['allergies']:[])]:[])].map(key=><label key={key} className={`text-sm font-medium text-slate-700 ${['address','allergies'].includes(key)?'sm:col-span-2':''}`}><LocalizedText text={fieldLabels[key]||key.replace(/([A-Z])/g,' $1')} /><input required={key==='name'} type={key==='age'?'number':'text'} min="0" max={key==='age'?130:undefined} value={form[key]??''} onChange={e=>setForm({...form,[key]:key==='age'?(e.target.value===''?null:Number(e.target.value)):e.target.value})} aria-invalid={!!errors[key]} className={`field-control mt-1.5 h-11 ${errors[key]?'border-danger-600':''}`} />{errors[key]&&<span className="mt-1 block text-xs text-danger-700">{errors[key]}</span>}</label>)}
          {user.role==='patient'&&<LocationSelect value={form} onChange={value=>setForm({...form,...value})} required inputClassName="field-control mt-1.5 h-11 disabled:cursor-not-allowed disabled:bg-paper-sunken disabled:text-slate-400" labelClassName="text-sm font-medium text-slate-700" />}
        </div>
      </SettingsRow>
      <SettingsRow title="Language" text="Used for the app and for messages we send you.">
        <label className="block max-w-xs text-sm font-medium text-slate-700"><LocalizedText text="Preferred language" /><select className="field-control mt-1.5 h-11" value={form.preferredLanguage} onChange={e=>setForm({...form,preferredLanguage:e.target.value})}><option value="en">English</option><option value="hi">हिन्दी</option><option value="mr">मराठी</option></select></label>
        <div className="mt-5 flex flex-wrap items-center justify-between gap-3"><p className="text-sm text-slate-500"><LocalizedText text="Login email and approved professional credentials cannot be changed here." /></p><Button type="submit" loading={busy} disabled={busy}><LocalizedText text="Save profile" /></Button></div>
      </SettingsRow>
    </form>
    <form onSubmit={changePassword} className="border-t border-line">
      <SettingsRow title="Change password" text="Changing your password signs out all existing sessions. Use at least 10 characters." headingLevel="h3">
        <div className="grid max-w-md gap-4">{[['currentPassword','Current password'],['newPassword','New password'],['confirm','Confirm new password']].map(([key,label])=><label key={key} className="block text-sm font-medium text-slate-700"><LocalizedText text={label} /><input className="field-control mt-1.5 h-11" type="password" autoComplete={key==='currentPassword'?'current-password':'new-password'} required minLength={key==='currentPassword'?1:10} maxLength={72} value={password[key]} onChange={e=>setPassword({...password,[key]:e.target.value})} /></label>)}
          <div><Button type="submit" variant="dark" disabled={busy}><LocalizedText text="Change password and sign out" /></Button></div></div>
      </SettingsRow>
    </form>
  </section>;
}

// Display-only labels; the form keys sent to the API are unchanged.
const fieldLabels = { name: 'Full name', age: 'Age', gender: 'Gender', phone: 'Phone', address: 'Address', bloodGroup: 'Blood group', allergies: 'Allergies' };

function SettingsRow({ title, text, children, headingLevel = 'h3' }) {
  const Heading = headingLevel;
  return (
    <div className="grid gap-4 px-5 py-6 lg:grid-cols-[14rem_1fr] lg:gap-8">
      <div>
        <Heading className="text-sm font-semibold text-slate-950"><LocalizedText text={title} /></Heading>
        <p className="mt-1 text-sm leading-6 text-slate-500"><LocalizedText text={text} /></p>
      </div>
      <div className="min-w-0">{children}</div>
    </div>
  );
}
