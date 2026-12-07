import React, { useCallback, useEffect, useState } from 'react';
import SectionCard from './SectionCard';
import { getVoiceDashboard, voiceAction } from '../api/voice';

const button = 'rounded border border-brand-200 px-3 py-2 text-sm font-semibold text-brand-800 disabled:opacity-50';

// Status categories: colour is always paired with an icon and a text label.
const CATEGORY = {
  COMPLETED: { label: 'Completed', icon: '✓', cls: 'bg-green-50 text-green-800 ring-green-200' },
  IN_PROGRESS: { label: 'In progress', icon: '…', cls: 'bg-sky-50 text-sky-800 ring-sky-200' },
  NO_INPUT: { label: 'Answered, no choice', icon: '◌', cls: 'bg-amber-50 text-amber-900 ring-amber-200' },
  NOT_REACHED: { label: 'Not reached', icon: '✕', cls: 'bg-orange-50 text-orange-900 ring-orange-200' },
  FAILED: { label: 'Failed', icon: '!', cls: 'bg-red-50 text-red-800 ring-red-200' },
  ENDED: { label: 'Ended', icon: '–', cls: 'bg-slate-100 text-slate-700 ring-slate-200' }
};
const LANG = { en: 'English', hi: 'हिन्दी', mr: 'मराठी' };
const PURPOSE = { PATIENT_SELF_SERVICE: 'Patient call', APPOINTMENT_REMINDER: 'Reminder', FOLLOW_UP: 'Follow-up' };
const nice = v => v == null || v === 'null' ? '—' : String(v).toLowerCase().replace(/_/g, ' ').replace(/^./, c => c.toUpperCase());
const secs = v => v == null ? '—' : v >= 60 ? `${Math.floor(v / 60)}m ${Math.round(v % 60)}s` : `${Math.round(v)}s`;
const when = v => v ? new Intl.DateTimeFormat('en-IN', { dateStyle: 'medium', timeStyle: 'short', timeZone: 'Asia/Kolkata' }).format(new Date(v)) : '—';

function Badge({ category }) {
  const c = CATEGORY[category] || CATEGORY.ENDED;
  return <span className={`inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-xs font-semibold ring-1 ${c.cls}`}><span aria-hidden="true">{c.icon}</span>{c.label}</span>;
}

function Tile({ label, value, hint }) {
  return <div className="rounded-xl border border-slate-200 bg-white p-4">
    <p className="text-xs font-medium uppercase tracking-wide text-slate-500">{label}</p>
    <p className="mt-1 font-display text-3xl font-bold text-slate-900 tabular-nums">{value}</p>
    {hint && <p className="mt-1 text-xs text-slate-500">{hint}</p>}
  </div>;
}

function DailyBars({ daily }) {
  const [hover, setHover] = useState(null);
  const max = Math.max(1, ...daily.map(d => d.calls));
  const day = d => new Intl.DateTimeFormat('en-IN', { weekday: 'short', day: 'numeric', timeZone: 'UTC' }).format(new Date(`${d}T00:00:00Z`));
  return <div>
    <div className="relative flex h-40 items-end gap-3 border-b border-slate-200" role="img" aria-label={`Calls per day: ${daily.map(d => `${day(d.date)} ${d.calls}`).join(', ')}`}>
      {[0.5, 1].map(f => <div key={f} className="pointer-events-none absolute inset-x-0 border-t border-dashed border-slate-100" style={{ bottom: `${f * 100}%` }} />)}
      {daily.map((d, i) => <div key={d.date} className="relative flex h-full flex-1 items-end justify-center"
        onMouseEnter={() => setHover(i)} onMouseLeave={() => setHover(null)} onFocus={() => setHover(i)} onBlur={() => setHover(null)} tabIndex={0}>
        <div className={`w-full max-w-[2.5rem] rounded-t transition-opacity ${hover != null && hover !== i ? 'opacity-50' : ''}`}
          style={{ height: d.calls ? `${(d.calls / max) * 100}%` : '2px', background: d.calls ? '#176f5d' : '#e2e8f0' }} />
        {hover === i && <div role="tooltip" className="absolute bottom-full z-10 mb-2 w-max rounded-lg border border-slate-200 bg-white px-3 py-2 text-xs shadow-lg">
          <p className="font-semibold text-slate-900">{day(d.date)}</p>
          <p className="text-slate-700">{d.calls} calls · {d.connected} connected · {d.completed} completed</p>
        </div>}
      </div>)}
    </div>
    <div className="mt-1 flex gap-3">{daily.map(d => <span key={d.date} className="flex-1 text-center text-xs text-slate-500">{day(d.date)}</span>)}</div>
  </div>;
}

function Breakdown({ title, counts, render }) {
  const entries = Object.entries(counts || {}).sort((a, b) => b[1] - a[1]);
  const total = entries.reduce((s, [, n]) => s + n, 0);
  return <div>
    <h4 className="mb-2 text-sm font-semibold text-slate-800">{title}</h4>
    {!entries.length ? <p className="text-sm text-slate-500">No calls this week.</p> : <ul className="space-y-2">{entries.map(([k, n]) => <li key={k} className="text-sm">
      <div className="flex items-center justify-between gap-2">{render(k)}<span className="tabular-nums text-slate-700">{n} <span className="text-slate-400">({Math.round((n / total) * 100)}%)</span></span></div>
      <div className="mt-1 h-1.5 rounded-full bg-slate-100"><div className="h-1.5 rounded-full bg-brand-600" style={{ width: `${(n / total) * 100}%` }} /></div>
    </li>)}</ul>}
  </div>;
}

export default function AdminCallDashboard() {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [notes, setNotes] = useState({});
  const load = useCallback(async () => {
    try { setData(await getVoiceDashboard()); setError(''); } catch (e) { setError(e.response?.data?.message || 'Unable to load the call dashboard.'); }
  }, []);
  useEffect(() => { load(); const t = setInterval(load, 30000); return () => clearInterval(t); }, [load]);

  async function resolve(id) {
    setBusy(true);
    try { await voiceAction(`callbacks/${id}/resolve`, { value: notes[id] }); setNotes({ ...notes, [id]: '' }); await load(); }
    catch (e) { setError(e.response?.data?.message || 'Unable to resolve this callback.'); }
    finally { setBusy(false); }
  }

  const refresh = <button className={button} disabled={busy} onClick={load}>Refresh</button>;
  if (!data) return <SectionCard title="Call Dashboard" action={refresh}>{error ? <p role="alert" className="rounded bg-red-50 p-3 text-red-800">{error}</p> : <p role="status">Loading…</p>}</SectionCard>;
  const k = data.kpis;
  return <SectionCard title="Call Dashboard" action={refresh}>
    <div className="space-y-6">
      {error && <p role="alert" className="rounded bg-red-50 p-3 text-red-800">{error}</p>}
      <p className="text-sm text-slate-600">
        Calling is <span className="font-semibold">{data.calling.enabled ? 'on' : 'off'}</span> · provider {data.calling.mode} · {data.calling.usedToday} of {data.calling.dailyLimit} calls used today · updated {when(data.generatedAt)}
      </p>

      <div className="grid grid-cols-2 gap-3 md:grid-cols-4">
        <Tile label="Calls today" value={k.callsToday} />
        <Tile label="Calls (7 days)" value={k.callsWeek} hint={`${k.connectedWeek} connected`} />
        <Tile label="Connect rate" value={k.connectRate == null ? '—' : `${Math.round(k.connectRate * 100)}%`} hint={`${k.completedWeek} completed`} />
        <Tile label="Avg. duration" value={secs(k.averageDurationSeconds)} hint="connected calls" />
        <Tile label="Failed / not reached" value={k.failedWeek} hint="last 7 days" />
        <Tile label="Appointments booked" value={k.bookedWeek} hint="by phone, 7 days" />
        <Tile label="Open callbacks" value={k.openCallbacks} hint="need staff action" />
      </div>

      <div className="grid gap-6 lg:grid-cols-[minmax(0,3fr)_minmax(0,2fr)]">
        <div className="rounded-xl border border-slate-200 p-4">
          <h4 className="mb-3 text-sm font-semibold text-slate-800">Calls per day (last 7 days)</h4>
          <DailyBars daily={data.daily} />
        </div>
        <div className="space-y-5 rounded-xl border border-slate-200 p-4">
          <Breakdown title="Call results (7 days)" counts={data.categories} render={k => <Badge category={k} />} />
          <Breakdown title="Languages" counts={data.languages} render={k => <span className="text-slate-700">{LANG[k] || nice(k)}</span>} />
        </div>
      </div>

      {data.openCallbacks.length > 0 && <div>
        <h4 className="mb-2 text-sm font-semibold text-slate-800">Callbacks to action ({data.openCallbacks.length})</h4>
        <ul className="divide-y divide-slate-100 rounded-xl border border-amber-200 bg-amber-50/40">
          {data.openCallbacks.map(c => <li key={c.id} className="flex flex-wrap items-end justify-between gap-3 p-3 text-sm">
            <div><p className="font-semibold text-slate-900">{c.patientName} <span className="font-normal text-slate-500">#{c.id}</span></p>
              <p className="text-slate-600">{nice(c.reason)} · {nice(c.status)} · requested {when(c.requestedAt)}</p></div>
            <div className="flex gap-2">
              <input aria-label={`Resolution note for callback ${c.id}`} placeholder="Resolution note" maxLength={500} className="rounded border border-slate-300 p-2"
                value={notes[c.id] || ''} onChange={e => setNotes({ ...notes, [c.id]: e.target.value })} />
              <button className={button} disabled={busy || !notes[c.id]?.trim()} onClick={() => resolve(c.id)}>Resolve</button>
            </div>
          </li>)}
        </ul>
      </div>}

      {data.failures.length > 0 && <div>
        <h4 className="mb-2 text-sm font-semibold text-slate-800">Recent failures</h4>
        <ul className="space-y-2">{data.failures.map(f => <li key={f.attemptId} className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-red-100 bg-red-50/40 p-3 text-sm">
          <span><span className="font-semibold">{f.patientName}</span> · {when(f.startedAt)}</span>
          <span className="text-slate-700">{nice(f.transportStatus)}{f.errorCode && ` · code ${f.errorCode}`}{f.reason && ` · ${nice(f.reason)}`}</span>
          <Badge category={f.category} />
        </li>)}</ul>
      </div>}

      <div>
        <h4 className="mb-2 text-sm font-semibold text-slate-800">Recent calls</h4>
        {!data.recentCalls.length ? <p className="text-sm text-slate-500">No calls in the last 30 days.</p> : <div className="overflow-x-auto rounded-xl border border-slate-200">
          <table className="min-w-full text-left text-sm">
            <thead className="bg-slate-50 text-xs uppercase tracking-wide text-slate-500"><tr>
              {['When', 'Patient', 'Type', 'Language', 'Duration', 'Outcome', 'Result'].map(h => <th key={h} scope="col" className="px-3 py-2 font-semibold">{h}</th>)}
            </tr></thead>
            <tbody className="divide-y divide-slate-100">{data.recentCalls.map(c => <tr key={c.attemptId}>
              <td className="whitespace-nowrap px-3 py-2 text-slate-700">{when(c.startedAt)}</td>
              <td className="px-3 py-2"><span className="font-medium text-slate-900">{c.patientName}</span>{c.phoneLast4 && <span className="text-slate-400"> ··{c.phoneLast4}</span>}</td>
              <td className="px-3 py-2 text-slate-700">{PURPOSE[c.purpose] || nice(c.purpose)}{c.mode === 'mock' && <span className="ml-1 text-xs text-slate-400">(demo)</span>}</td>
              <td className="px-3 py-2 text-slate-700">{LANG[c.language] || nice(c.language)}</td>
              <td className="px-3 py-2 tabular-nums text-slate-700">{secs(c.durationSeconds)}</td>
              <td className="px-3 py-2 text-slate-700">{nice(c.outcome)}</td>
              <td className="px-3 py-2"><Badge category={c.category} /></td>
            </tr>)}</tbody>
          </table>
        </div>}
      </div>
    </div>
  </SectionCard>;
}
