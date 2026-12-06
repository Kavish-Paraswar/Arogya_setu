import LocalizedText from './LocalizedText';
import React, { useState } from 'react';
import api from '../api/client';
import { apiError } from '../utils/apiError';
import { useAuth } from '../state/AuthContext';
import { useLocale } from '../state/LocaleContext';
import Button from './Button';
import LocationSelect from './LocationSelect';
import { useFeatures } from '../state/useFeatures';
export default function AccountSettings() {
  const { user, refreshUser, logout } = useAuth(); const { setLanguage }=useLocale(); const features=useFeatures();
  const [form,setForm]=useState({name:user.name,preferredLanguage:user.preferredLanguage||'en',...(user.patientProfile||{})});
  const [password,setPassword]=useState({currentPassword:'',newPassword:'',confirm:''});
  const [error,setError]=useState(''),[message,setMessage]=useState(''),[busy,setBusy]=useState(false),[errors,setErrors]=useState({});
  const save=async(e)=>{e.preventDefault();if(busy)return;setBusy(true);setError('');setErrors({});try{const {id,userId,...payload}=form;await api.patch('/account/profile',payload);await refreshUser();setLanguage(form.preferredLanguage);setMessage('Profile updated. Historical appointment details are unchanged.');}catch(e){setError(apiError(e));setErrors(e.response?.data?.fieldErrors||{});}finally{setBusy(false);}};
  const changePassword=async(e)=>{e.preventDefault();if(password.newPassword!==password.confirm){setError('Passwords do not match.');return;}setBusy(true);setError('');try{await api.post('/account/password',password);logout();}catch(e){setError(apiError(e));}finally{setBusy(false);}};
  return <section className="space-y-5 rounded-lg border bg-white p-5"><h2 className="text-xl font-semibold"><LocalizedText text="Edit profile" /></h2>{error&&<p role="alert" className="text-rose-700">{error}</p>}{message&&<p role="status" className="text-emerald-700">{message}</p>}
    <form onSubmit={save} className="grid gap-3 sm:grid-cols-2">{['name',...(user.role==='patient'?['age','gender','phone','address','bloodGroup',...(features.allergyCheck?['allergies']:[])]:[])].map(key=><label key={key} className="text-sm">{key.replace(/([A-Z])/g,' $1')}<input required={key==='name'} type={key==='age'?'number':'text'} min="0" max={key==='age'?130:undefined} value={form[key]??''} onChange={e=>setForm({...form,[key]:key==='age'?(e.target.value===''?null:Number(e.target.value)):e.target.value})} aria-invalid={!!errors[key]} className="mt-1 block w-full rounded border p-2" />{errors[key]&&<span className="text-rose-700">{errors[key]}</span>}</label>)}
      {user.role==='patient'&&<LocationSelect value={form} onChange={value=>setForm({...form,...value})} required />}
      <label><LocalizedText text="Preferred language" /><select className="block w-full rounded border p-2" value={form.preferredLanguage} onChange={e=>setForm({...form,preferredLanguage:e.target.value})}><option value="en">English</option><option value="hi">हिन्दी</option><option value="mr">मराठी</option></select></label><Button type="submit" disabled={busy}><LocalizedText text="Save profile" /></Button>
    </form><p className="text-sm text-slate-500"><LocalizedText text="Login email and approved professional credentials cannot be changed here." /></p>
    <form onSubmit={changePassword} className="space-y-3 border-t pt-4"><h2 className="text-lg font-semibold"><LocalizedText text="Change password" /></h2><p><LocalizedText text="Changing your password signs out all existing sessions. Use at least 10 characters." /></p>{[['currentPassword','Current password'],['newPassword','New password'],['confirm','Confirm new password']].map(([key,label])=><label key={key} className="block">{label}<input className="block w-full rounded border p-2" type="password" autoComplete={key==='currentPassword'?'current-password':'new-password'} required minLength={key==='currentPassword'?1:10} maxLength={72} value={password[key]} onChange={e=>setPassword({...password,[key]:e.target.value})} /></label>)}<Button type="submit" disabled={busy}><LocalizedText text="Change password and sign out" /></Button></form>
  </section>;
}
