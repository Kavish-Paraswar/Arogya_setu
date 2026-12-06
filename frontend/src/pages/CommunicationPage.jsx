import React, { useCallback, useEffect, useState } from 'react';
import DashboardLayout from '../layouts/DashboardLayout';
import SectionCard from '../components/SectionCard';
import VoiceOperations from '../components/VoiceOperations';
import VoiceMetrics from '../components/VoiceMetrics';
import SelfServiceCallPanel from '../components/SelfServiceCallPanel';
import AdminCallDashboard from '../components/AdminCallDashboard';
import { useAuth } from '../state/AuthContext';
import { useLocale } from '../state/LocaleContext';
import { voiceCopy } from '../i18n/voice';
import { voiceTerm } from '../i18n/voiceTerms';
import { getVoiceOverview, getVoicePreferences, saveVoicePreferences, voiceAction } from '../api/voice';
import { validateVoicePreferences, voicePreferencePayload, activeVoiceJob } from '../utils/voice';

const button = 'rounded border border-brand-200 px-3 py-2 text-sm font-semibold text-brand-800 disabled:opacity-50';
const input = 'mt-1 block w-full rounded border border-slate-300 p-2';

export default function CommunicationPage() {
  const { user } = useAuth(); const { language } = useLocale(); const t = voiceCopy[language] || voiceCopy.en;
  const label = value => voiceTerm(value, language);
  const [data, setData] = useState(null); const [prefs, setPrefs] = useState(null); const [page, setPage] = useState(0);
  const [busy, setBusy] = useState(false); const [error, setError] = useState(''); const [message, setMessage] = useState('');
  const [notes, setNotes] = useState({}); const [scenarios, setScenarios] = useState({});
  const load = useCallback(async () => {
    const [overview, preferences] = await Promise.all([getVoiceOverview(page), user.role === 'patient' ? getVoicePreferences() : Promise.resolve(null)]);
    setData(overview); setPrefs(preferences);
  }, [page, user.role]);
  useEffect(() => { let alive = true; load().catch(e => { if (alive) setError(e.response?.data?.message || t.error); }); return () => { alive = false; }; }, [load, t.error]);
  async function perform(fn) {
    setBusy(true); setError(''); setMessage('');
    try { await fn(); await load(); setMessage(t.success); } catch(e) { setError(e.response?.data?.message || t.error); } finally { setBusy(false); }
  }
  const action = (path, value) => perform(() => voiceAction(path, value));
  const date = value => value ? new Intl.DateTimeFormat(language, { dateStyle: 'medium', timeStyle: 'short', timeZone: prefs?.timezone || 'Asia/Kolkata' }).format(new Date(value)) : '—';
  const field = (key, text, type = 'text') => <label key={key} className="text-sm">{text}<input className={input} type={type} value={prefs[key] || ''} onChange={e => setPrefs({ ...prefs, [key]: e.target.value, ...(key === 'phone' ? { consent: false, verifiedAt: null, verificationMethod: null } : {}) })} required /></label>;
  return <DashboardLayout role={user.role} title={t.title} subtitle={t.reminder}>
    {error && <p role="alert" className="rounded bg-red-50 p-3 text-red-800">{error}</p>}
    {message && <p role="status" className="rounded bg-green-50 p-3 text-green-800">{message}</p>}
    {!data ? <p role="status">{t.loading}</p> : <>
      <div className="flex flex-wrap items-center justify-between gap-3 rounded border border-amber-200 bg-amber-50 p-4">
        <div><p className="font-semibold">{data.mode === 'mock' ? t.mock : t.live}</p><p className="text-sm">{data.callingEnabled ? t.enabled : t.disabled}</p></div>
        <button className={button} disabled={busy} onClick={() => perform(load)}>{t.refresh}</button>
        {user.role === 'admin' && <button className={button} disabled={busy} onClick={() => { if (window.confirm(data.callingEnabled ? t.disable : t.enable)) action('control', { enabled: !data.callingEnabled }); }}>{data.callingEnabled ? t.disable : t.enable}</button>}
      </div>
      {user.role === 'admin' && <AdminCallDashboard />}
      <VoiceOperations role={user.role} language={language} perform={perform} busy={busy} />
      {user.role === 'patient' && <SelfServiceCallPanel preferences={prefs} callingEnabled={data.callingEnabled} mode={data.mode} simulationAllowed={data.simulationAllowed} onChanged={load} siteLanguage={language} jobs={data.jobs} />}
      <VoiceMetrics metrics={data.metrics} language={language} t={t} />
      {user.role === 'patient' && (data.proposals || []).length > 0 && <SectionCard title={t.proposals}><ul className="space-y-3">{data.proposals.map(p => <li key={p.proposalId} className="rounded border p-3"><p>#{p.appointmentId} → {p.date} {p.time} ({p.timezone})</p><p>{p.location}</p><p>{t.proposalExpires}: {date(p.expiresAt)}</p><p className="text-sm">{t.proposalNotice}</p><button className={button} disabled={busy} onClick={() => { if (window.confirm(`${t.confirmProposal}: ${p.date} ${p.time} (${p.timezone}) · ${p.location}?`)) action(`proposals/${p.proposalId}/confirm`); }}>{t.confirmProposal}</button></li>)}</ul></SectionCard>}
      {prefs && <SectionCard title={t.preferences}><form className="space-y-4" onSubmit={e => { e.preventDefault(); if (validateVoicePreferences(prefs)) { setError(t.invalid); return; } perform(() => saveVoicePreferences(voicePreferencePayload(prefs))); }}>
        <div className="grid gap-4 sm:grid-cols-2">{field('phone', t.phone, 'tel')}{field('timezone', t.timezone)}
          <label className="text-sm">{t.language}<select className={input} value={prefs.language} onChange={e => setPrefs({ ...prefs, language: e.target.value })}><option value="en">English</option><option value="hi">हिन्दी</option><option value="mr">मराठी</option></select></label>
          {field('windowStart', t.start, 'time')}{field('windowEnd', t.end, 'time')}</div>
        <p className="text-sm">{t.verified}: {prefs.verifiedAt ? `${prefs.verificationMethod} · ${date(prefs.verifiedAt)}` : t.none}</p>
        <label className="flex items-start gap-3 text-sm"><input type="checkbox" checked={prefs.consent} onChange={e => setPrefs({ ...prefs, consent: e.target.checked })} />{t.consent}</label>
        <div className="flex flex-wrap gap-2"><button className={button} disabled={busy} type="submit">{t.save}</button>
          <button className={button} disabled={busy || !prefs.phone} type="button" onClick={() => perform(() => saveVoicePreferences({ ...voicePreferencePayload(prefs), consent: false }))}>{t.stop}</button>
          {data.simulationAllowed && <button className={button} disabled={busy || !prefs.phone} type="button" onClick={() => action('preferences/simulate-verification')}>{t.verify}</button>}</div>
      </form></SectionCard>}
      <SectionCard title={t.followups}>{!data.followups.length ? <p>{t.empty}</p> : <ul className="space-y-3">{data.followups.map(f => <li className="rounded border p-3" key={f.id}><p className="font-medium">#{f.id} · {date(f.dueAt)}</p><p>{f.approvedMessage}</p><p className="text-sm text-slate-600">{label(f.status)}</p>{user.role !== 'patient' && !['COMPLETED', 'CANCELLED'].includes(f.status) && <button className={button} disabled={busy} onClick={() => { if (window.confirm(t.complete)) action(`followups/${f.id}/status`, { value: 'COMPLETED' }); }}>{t.complete}</button>}</li>)}</ul>}</SectionCard>
      <SectionCard title={t.callbacks}>{!data.callbacks.length ? <p>{t.empty}</p> : <ul className="space-y-3">{data.callbacks.map(c => <li key={c.id} className="rounded border p-3"><p>#{c.id} · {label(c.reason)} · {label(c.status)}</p><p>{c.resolutionNote}</p>{user.role !== 'patient' && c.status !== 'RESOLVED' && <div className="mt-2 flex flex-wrap gap-2"><label>{t.note}<input maxLength={500} className={input} value={notes[c.id] || ''} onChange={e => setNotes({ ...notes, [c.id]: e.target.value })} /></label><button className={button} disabled={busy || !notes[c.id]?.trim()} onClick={() => action(`callbacks/${c.id}/resolve`, { value: notes[c.id] })}>{t.resolve}</button></div>}</li>)}</ul>}</SectionCard>
      <SectionCard title={`${t.jobs} (${data.totalJobs})`}>{!data.jobs.length ? <p>{t.empty}</p> : <ul className="space-y-4">{data.jobs.map(j => <li key={j.id} className="rounded border p-3"><div className="flex flex-wrap justify-between gap-2"><p className="font-semibold">#{j.id} · {label(j.purpose)}</p><span>{label(j.state)}</span></div><p className="text-sm">{date(j.scheduledAt)} · {j.mode} {j.reason && `· ${label(j.reason)}`}</p>
        {activeVoiceJob(j.state) && <button className={`${button} mt-2`} disabled={busy} onClick={() => { if (window.confirm(t.cancel)) action(`jobs/${j.id}/cancel`); }}>{t.cancel}</button>}
        {user.role === 'admin' && ['SKIPPED', 'RETRY_SCHEDULED'].includes(j.state) && <button className={button} disabled={busy} onClick={() => action(`jobs/${j.id}/retry`)}>{t.retry}</button>}
        {j.attempts.map(a => <div key={a.id} className="mt-3 border-t pt-2 text-sm"><p>{t.status}: {label(a.status)} · {t.outcome}: {label(a.outcome)} · {a.language}</p>
          {data.simulationAllowed && j.purpose !== 'PATIENT_SELF_SERVICE' && j.mode === 'mock' && !a.endedAt && activeVoiceJob(j.state) && <div className="mt-2 flex flex-wrap gap-2"><select aria-label={t.simulate} className="rounded border p-2" value={scenarios[a.id] || 'CALLBACK_REQUESTED'} onChange={e => setScenarios({ ...scenarios, [a.id]: e.target.value })}>{['CALLBACK_REQUESTED', 'RESCHEDULE_REQUESTED', j.purpose === 'APPOINTMENT_REMINDER' ? 'ATTENDANCE_CONFIRMED' : 'FOLLOW_UP_ACKNOWLEDGED', 'BUSY', 'NO_ANSWER', 'FAILED', 'OPTED_OUT', 'WRONG_PERSON', 'DISPATCH_TIMEOUT'].map(s => <option key={s} value={s}>{label(s)}</option>)}</select><button className={button} disabled={busy} onClick={() => action(`attempts/${a.id}/simulate`, { value: scenarios[a.id] || 'CALLBACK_REQUESTED' })}>{t.simulate}</button></div>}</div>)}
      </li>)}</ul>}<div className="mt-4 flex gap-2"><button className={button} disabled={page === 0 || busy} onClick={() => setPage(page - 1)}>{t.previous}</button><button className={button} disabled={page + 1 >= data.pages || busy} onClick={() => setPage(page + 1)}>{t.next}</button></div></SectionCard>
    </>}
  </DashboardLayout>;
}
